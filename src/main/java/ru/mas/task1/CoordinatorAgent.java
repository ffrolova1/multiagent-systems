package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.FSMBehaviour;
import jade.core.behaviours.SimpleBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.Cli;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;
import ru.mas.common.SumMath;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Агент-координатор задачи 1.
 *
 * <p>Получает REQUEST {@code sum} с диапазоном {@code A,B}, делит его поровну
 * между вычислителями, собирает CONFIRM и отвечает итоговой суммой. Список
 * вычислителей может быть передан аргументом {@code -calculators=...}
 * (задача 1а) либо найден через DF (задача 1б).</p>
 *
 * <p>Логика оформлена как FSM из двух состояний: WAITING (ожидание запроса) и
 * COMPUTING (вычисление). В состоянии COMPUTING новые запросы получают REFUSE
 * (задача 1в). Дополнительно координатор умеет отвечать на CFP по Contract Net
 * (задача 1д) и корректно завершаться по kill-switch с дерегистрацией из DF
 * (задача 1з).</p>
 *
 * <p>Аргументы:</p>
 * <ul>
 *   <li>{@code -calculators=calc1,calc2,calc3} — фиксированный список (1а);</li>
 *   <li>без аргумента — поиск вычислителей в DF и периодическое обновление (1б);</li>
 *   <li>{@code -computeTimeoutMs=15000} — таймаут ожидания вычислителей;</li>
 *   <li>{@code -elected=true} — координатор создан выборами (информационно).</li>
 * </ul>
 */
public class CoordinatorAgent extends Agent {

    private static final String STATE_WAITING = "WAITING";
    private static final String STATE_COMPUTING = "COMPUTING";

    private final List<AID> fixedCalculators = new ArrayList<>();
    private volatile List<AID> calculators = List.of();

    private volatile boolean busy = false;
    private long computeTimeoutMs = 15_000;
    private TaskSession session;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        computeTimeoutMs = cli.getLong("computeTimeoutMs", 15_000);

        for (String name : cli.getList("calculators", "")) {
            fixedCalculators.add(new AID(name, AID.ISLOCALNAME));
        }

        if (fixedCalculators.isEmpty()) {
            refreshCalculatorsFromDf();
            addBehaviour(new TickerBehaviour(this, 2_000) {
                @Override
                protected void onTick() {
                    refreshCalculatorsFromDf();
                }
            });
        } else {
            calculators = List.copyOf(fixedCalculators);
        }

        try {
            DfUtils.register(this, Protocol.SERVICE_COORDINATOR, getLocalName());
            Log.info(getLocalName(), "Зарегистрирован в DF как " + Protocol.SERVICE_COORDINATOR);
        } catch (FIPAException e) {
            Log.error(getLocalName(), "Не удалось зарегистрироваться в DF: " + e.getMessage());
        }

        addBehaviour(new ContractNetResponder());
        addBehaviour(new KillSwitchBehaviour());

        FSMBehaviour fsm = new FSMBehaviour(this);
        fsm.registerFirstState(new WaitingState(), STATE_WAITING);
        fsm.registerState(new ComputingState(), STATE_COMPUTING);
        fsm.registerTransition(STATE_WAITING, STATE_COMPUTING, 1);
        fsm.registerTransition(STATE_COMPUTING, STATE_WAITING, 0);
        addBehaviour(fsm);

        Log.info(getLocalName(), "Готов к работе. Вычислители: " + names(calculators));
    }

    private void refreshCalculatorsFromDf() {
        List<AID> found = DfUtils.search(this, Protocol.SERVICE_CALCULATOR);
        if (!found.isEmpty()) {
            if (!names(found).equals(names(calculators))) {
                Log.info(getLocalName(), "Список вычислителей обновлён из DF: " + names(found));
            }
            calculators = List.copyOf(new LinkedHashSet<>(found));
        }
    }

    private static String names(List<AID> aids) {
        StringBuilder builder = new StringBuilder();
        for (AID aid : aids) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(aid.getLocalName());
        }
        return builder.length() == 0 ? "<пусто>" : builder.toString();
    }

    private boolean startTask(AID client, int a, int b, String conversationId,
                              boolean contractNet, String inReplyTo) {
        List<AID> available = List.copyOf(calculators);
        if (available.isEmpty()) {
            Log.warn(getLocalName(), "Нет доступных вычислителей");
            sendFinal(client, conversationId, contractNet, inReplyTo,
                    false, "Нет доступных вычислителей");
            return false;
        }

        List<SumMath.Range> parts = SumMath.split(a, b, available.size());
        TaskSession newSession = new TaskSession();
        newSession.client = client;
        newSession.clientConversationId = conversationId;
        newSession.subConversationId = Messages.newConversationId("sum-sub");
        newSession.contractNet = contractNet;
        newSession.inReplyTo = inReplyTo;
        newSession.pending = parts.size();
        newSession.deadline = System.currentTimeMillis() + computeTimeoutMs;
        session = newSession;
        busy = true;

        Log.info(getLocalName(), "TASK " + (contractNet ? "[ContractNet] " : "")
                + "[" + SumMath.low(a, b) + ";" + SumMath.high(a, b) + "]"
                + " от " + client.getLocalName()
                + " на " + parts.size() + " частей, все вычислители: " + names(available));

        for (int i = 0; i < parts.size(); i++) {
            SumMath.Range range = parts.get(i);
            AID calculator = available.get(i);
            ACLMessage request = Messages.request(calculator, Protocol.SUM_LANGUAGE,
                    range.from() + "," + range.to(), newSession.subConversationId);
            send(request);
            Log.info(getLocalName(), "  -> " + calculator.getLocalName() + " " + range);
        }
        return true;
    }

    private void handleCalculatorReply(ACLMessage message) {
        if (session == null) {
            return;
        }
        int performative = message.getPerformative();
        if (performative == ACLMessage.CONFIRM) {
            try {
                long part = Long.parseLong(Messages.text(message));
                session.sum += part;
                session.pending--;
                Log.info(getLocalName(), "CONFIRM от " + message.getSender().getLocalName()
                        + " = " + part + ", осталось " + session.pending);
            } catch (NumberFormatException e) {
                session.failed = true;
                session.pending--;
                Log.warn(getLocalName(), "Некорректный CONFIRM от " + message.getSender().getLocalName());
            }
        } else if (performative == ACLMessage.REFUSE || performative == ACLMessage.FAILURE) {
            session.failed = true;
            session.pending--;
            Log.warn(getLocalName(), Messages.performativeName(performative) + " от "
                    + message.getSender().getLocalName() + ": " + Messages.text(message)
                    + ", осталось " + session.pending);
        }
    }

    private void finishTaskIfReady() {
        if (session == null || session.pending > 0) {
            return;
        }
        TaskSession finished = session;
        session = null;
        busy = false;

        if (finished.failed) {
            sendFinal(finished.client, finished.clientConversationId, finished.contractNet,
                    finished.inReplyTo, false, "Хотя бы один вычислитель не смог выполнить часть задачи");
        } else {
            sendFinal(finished.client, finished.clientConversationId, finished.contractNet,
                    finished.inReplyTo, true, String.valueOf(finished.sum));
        }
    }

    private void sendFinal(AID client, String conversationId, boolean contractNet,
                           String inReplyTo, boolean success, String content) {
        ACLMessage reply = new ACLMessage(success ? (contractNet ? ACLMessage.INFORM : ACLMessage.CONFIRM)
                : ACLMessage.FAILURE);
        reply.addReceiver(client);
        reply.setLanguage(contractNet ? Protocol.SUM_CN_LANGUAGE : Protocol.SUM_LANGUAGE);
        reply.setConversationId(conversationId);
        if (inReplyTo != null) {
            reply.setInReplyTo(inReplyTo);
        }
        reply.setContent(content);
        send(reply);

        if (success) {
            Log.info(getLocalName(), "РЕЗУЛЬТАТ " + (contractNet ? "[ContractNet] " : "")
                    + "= " + content + " -> " + client.getLocalName());
        } else {
            Log.warn(getLocalName(), "FAILURE -> " + client.getLocalName() + ": " + content);
        }
    }

    private void refuseExternal(ACLMessage message) {
        int performative = message.getPerformative();
        String language = message.getLanguage();
        ACLMessage reply = message.createReply();
        reply.setPerformative(ACLMessage.REFUSE);
        reply.setLanguage(language);
        reply.setContent("Координатор занят вычислением");
        send(reply);
        Log.info(getLocalName(), "REFUSE -> " + message.getSender().getLocalName()
                + " (" + Messages.performativeName(performative) + ")");
    }

    private static int[] parseRange(String content) {
        String[] parts = content.split(",");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Ожидается 'A,B'");
        }
        return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
    }

    @Override
    protected void takeDown() {
        DfUtils.deregisterQuietly(CoordinatorAgent.this);
        Log.info(getLocalName(), "Завершил работу и дерегистрирован из DF.");
    }

    private static final class TaskSession {
        private AID client;
        private String clientConversationId;
        private String subConversationId;
        private int pending;
        private long sum;
        private boolean failed;
        private boolean contractNet;
        private String inReplyTo;
        private long deadline;
    }

    /**
     * Состояние WAITING: ждём обычный REQUEST или ACCEPT_PROPOSAL от ContractNet.
     */
    private class WaitingState extends SimpleBehaviour {
        private final MessageTemplate template = MessageTemplate.or(
                MessageTemplate.and(
                        MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                        MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE)),
                MessageTemplate.and(
                        MessageTemplate.MatchPerformative(ACLMessage.ACCEPT_PROPOSAL),
                        MessageTemplate.MatchLanguage(Protocol.SUM_CN_LANGUAGE)));

        private boolean finished;

        @Override
        public void onStart() {
            finished = false;
            Log.info(getLocalName(), "Состояние WAITING: ожидаю запрос заказчика");
        }

        @Override
        public void action() {
            ACLMessage message = receive(template);
            if (message == null) {
                block();
                return;
            }

            try {
                int[] range = parseRange(Messages.text(message));
                String conversationId = message.getConversationId();
                if (conversationId == null || conversationId.isBlank()) {
                    conversationId = Messages.newConversationId("sum");
                }
                boolean contractNet = message.getPerformative() == ACLMessage.ACCEPT_PROPOSAL;
                finished = startTask(message.getSender(), range[0], range[1], conversationId,
                        contractNet, message.getReplyWith());
            } catch (Exception e) {
                ACLMessage reply = message.createReply();
                reply.setPerformative(ACLMessage.FAILURE);
                reply.setContent("Некорректный запрос: " + e.getMessage());
                send(reply);
                Log.warn(getLocalName(), "Некорректный запрос от "
                        + message.getSender().getLocalName() + ": " + e.getMessage());
            }
        }

        @Override
        public boolean done() {
            return finished;
        }

        @Override
        public int onEnd() {
            return 1;
        }
    }

    /**
     * Состояние COMPUTING: собираем ответы вычислителей, новым клиентам
     * отвечаем REFUSE.
     */
    private class ComputingState extends SimpleBehaviour {
        private final MessageTemplate externalTemplate = MessageTemplate.or(
                MessageTemplate.and(
                        MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                        MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE)),
                MessageTemplate.and(
                        MessageTemplate.MatchPerformative(ACLMessage.ACCEPT_PROPOSAL),
                        MessageTemplate.MatchLanguage(Protocol.SUM_CN_LANGUAGE)));

        private final MessageTemplate calculatorTemplate = MessageTemplate.and(
                MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE),
                MessageTemplate.or(
                        MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                        MessageTemplate.or(
                                MessageTemplate.MatchPerformative(ACLMessage.REFUSE),
                                MessageTemplate.MatchPerformative(ACLMessage.FAILURE))));

        private boolean finished;

        @Override
        public void onStart() {
            finished = false;
            Log.info(getLocalName(), "Состояние COMPUTING: ожидаю ответы вычислителей");
        }

        @Override
        public void action() {
            ACLMessage external = receive(externalTemplate);
            if (external != null) {
                refuseExternal(external);
            }

            ACLMessage fromCalculator = receive(calculatorTemplate);
            if (fromCalculator != null && session != null
                    && session.subConversationId.equals(fromCalculator.getConversationId())) {
                handleCalculatorReply(fromCalculator);
            } else if (fromCalculator != null) {
                // Чужой/устаревший ответ — игнорируем.
                Log.debug(getLocalName(), "Игнорирую ответ с conversationId="
                        + fromCalculator.getConversationId());
            }

            if (session != null && System.currentTimeMillis() > session.deadline) {
                Log.warn(getLocalName(), "Таймаут ожидания вычислителей");
                session.failed = true;
                session.pending = 0;
            }

            if (session != null && session.pending == 0) {
                finishTaskIfReady();
                finished = true;
            } else if (external == null && fromCalculator == null) {
                block(50);
            }
        }

        @Override
        public boolean done() {
            return finished;
        }

        @Override
        public int onEnd() {
            return 0;
        }
    }

    /**
     * Задача 1д: ответ на CFP по Contract Net. Координатор предлагает свои
     * услуги, а после ACCEPT_PROPOSAL реальная задача запускается через FSM.
     */
    private class ContractNetResponder extends CyclicBehaviour {
        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.CFP),
                MessageTemplate.MatchLanguage(Protocol.SUM_CN_LANGUAGE));

        @Override
        public void action() {
            ACLMessage cfp = receive(template);
            if (cfp == null) {
                block();
                return;
            }

            if (busy) {
                ACLMessage refuse = cfp.createReply();
                refuse.setPerformative(ACLMessage.REFUSE);
                refuse.setLanguage(Protocol.SUM_CN_LANGUAGE);
                refuse.setContent("Координатор занят");
                send(refuse);
                Log.info(getLocalName(), "CFP -> REFUSE (занят) для " + cfp.getSender().getLocalName());
                return;
            }

            try {
                parseRange(Messages.text(cfp));
                ACLMessage propose = cfp.createReply();
                propose.setPerformative(ACLMessage.PROPOSE);
                propose.setLanguage(Protocol.SUM_CN_LANGUAGE);
                propose.setContent(Messages.text(cfp));
                int[] range = parseRange(Messages.text(cfp));
                propose.addUserDefinedParameter("cost",
                        String.valueOf(1 + Math.abs((long) range[1] - range[0])));
                propose.setReplyWith(Messages.newConversationId("propose"));
                send(propose);
                Log.info(getLocalName(), "CFP -> PROPOSE для " + cfp.getSender().getLocalName());
            } catch (Exception e) {
                ACLMessage refuse = cfp.createReply();
                refuse.setPerformative(ACLMessage.REFUSE);
                refuse.setLanguage(Protocol.SUM_CN_LANGUAGE);
                refuse.setContent("Некорректный CFP: " + e.getMessage());
                send(refuse);
            }
        }
    }

    /**
     * Задача 1з: kill-switch. По REQUEST с языком control и содержимым
     * shutdown/kill координатор дерегистрируется и завершается.
     */
    private class KillSwitchBehaviour extends CyclicBehaviour {
        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.MatchLanguage(Protocol.CONTROL_LANGUAGE));

        @Override
        public void action() {
            ACLMessage message = receive(template);
            if (message == null) {
                block();
                return;
            }

            String command = Messages.text(message).toLowerCase();
            if (command.equals("shutdown") || command.equals("kill")) {
                Log.warn(getLocalName(), "KILL-SWITCH от " + message.getSender().getLocalName()
                        + ": дерегистрируюсь и завершаюсь");

                ACLMessage bye = new ACLMessage(ACLMessage.INFORM);
                bye.setLanguage(Protocol.CONTROL_LANGUAGE);
                bye.setContent("coordinator-shutdown");
                for (AID calculator : calculators) {
                    bye.addReceiver(calculator);
                }
                if (!calculators.isEmpty()) {
                    send(bye);
                }

                DfUtils.deregisterQuietly(CoordinatorAgent.this);
                doDelete();
            } else {
                ACLMessage reply = message.createReply();
                reply.setPerformative(ACLMessage.REFUSE);
                reply.setContent("Неизвестная команда: " + command);
                send(reply);
            }
        }
    }
}

