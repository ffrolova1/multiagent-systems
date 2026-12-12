package ru.mas.task1;

import jade.core.Agent;
import jade.core.behaviours.FSMBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.SimpleBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.Cli;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;
import ru.mas.common.SumMath;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Агент-вычислитель задачи 1.
 *
 * <p>Умеет:</p>
 * <ul>
 *   <li>принимать REQUEST на языке {@code sum} с содержимым {@code A,B} и
 *       отвечать CONFIRM с суммой чисел от A до B включительно (задача 1а);</li>
 *   <li>регистрироваться в DF под типом {@code sum-calculation} (задача 1б);</li>
 *   <li>работать как конечный автомат из двух состояний: ожидание запроса и
 *       вычисление; во время вычисления отвечать REFUSE (задача 1в);</li>
 *   <li>выполнять вычисление одноразовым поведением в отдельном потоке через
 *       {@link ThreadedBehaviourFactory}, поэтому при {@code -refuse=false}
 *       вычислитель параллельно обслуживает нескольких координаторов
 *       (задача 1г).</li>
 * </ul>
 *
 * <p>Аргументы агента:</p>
 * <ul>
 *   <li>{@code -computeDelayMs=1200} — искусственная задержка вычисления;</li>
 *   <li>{@code -refuse=true|false} — отвечать ли REFUSE во время вычисления
 *       (для демонстрации 1в — true, для 1г — false).</li>
 * </ul>
 */
public class CalculatorAgent extends Agent {

    private static final String STATE_WAITING = "WAITING";
    private static final String STATE_COMPUTING = "COMPUTING";

    private final ThreadedBehaviourFactory threadedFactory = new ThreadedBehaviourFactory();
    private final AtomicInteger activeTasks = new AtomicInteger(0);

    private volatile boolean refuseWhileBusy = true;
    private int computeDelayMs = 1_200;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        refuseWhileBusy = cli.getBoolean("refuse", true);
        computeDelayMs = cli.getInt("computeDelayMs", 1_200);

        try {
            DfUtils.register(this, Protocol.SERVICE_CALCULATOR, getLocalName());
            Log.info(getLocalName(), "Зарегистрирован в DF как " + Protocol.SERVICE_CALCULATOR
                    + " (refuseWhileBusy=" + refuseWhileBusy + ", delay=" + computeDelayMs + " мс)");
        } catch (FIPAException e) {
            Log.error(getLocalName(), "Не удалось зарегистрироваться в DF: " + e.getMessage());
        }

        FSMBehaviour fsm = new FSMBehaviour(this);
        fsm.registerFirstState(new WaitingState(), STATE_WAITING);
        fsm.registerState(new ComputingState(), STATE_COMPUTING);
        fsm.registerTransition(STATE_WAITING, STATE_COMPUTING, 1);
        fsm.registerTransition(STATE_COMPUTING, STATE_WAITING, 0);
        addBehaviour(fsm);

        Log.info(getLocalName(), "Готов к работе. Состояние: " + STATE_WAITING);
    }

    private boolean startTask(ACLMessage request) {
        String content = Messages.text(request);
        String[] parts = content.split(",");
        if (parts.length != 2) {
            replyFailure(request, "Ожидается содержимое 'A,B', получено: '" + content + "'");
            return false;
        }

        try {
            int a = Integer.parseInt(parts[0].trim());
            int b = Integer.parseInt(parts[1].trim());
            activeTasks.incrementAndGet();
            SumTask task = new SumTask(request, a, b);
            addBehaviour(threadedFactory.wrap(task));
            Log.info(getLocalName(), "START " + SumMath.low(a, b) + ".." + SumMath.high(a, b)
                    + " от " + request.getSender().getLocalName()
                    + ", активных задач: " + activeTasks.get()
                    + " (activeTasks=" + activeTasks.get() + ")");
            return true;
        } catch (NumberFormatException e) {
            replyFailure(request, "Не удалось разобрать числа: '" + content + "'");
            return false;
        }
    }

    private void replyFailure(ACLMessage request, String reason) {
        ACLMessage reply = Messages.reply(request, ACLMessage.FAILURE, Protocol.SUM_LANGUAGE, reason);
        send(reply);
        Log.warn(getLocalName(), "FAILURE -> " + request.getSender().getLocalName() + ": " + reason);
    }

    private void replyRefuse(ACLMessage request) {
        if (activeTasks.get() == 0) {
            startTask(request);
            return;
        }
        ACLMessage reply = Messages.reply(request, ACLMessage.REFUSE, Protocol.SUM_LANGUAGE,
                "Вычислитель занят: активных задач " + activeTasks.get());
        send(reply);
        Log.info(getLocalName(), "REFUSE -> " + request.getSender().getLocalName()
                + " (занят, задач: " + activeTasks.get() + ")");
    }

    @Override
    protected void takeDown() {
        try {
            threadedFactory.interrupt();
        } catch (Exception ignored) {
            // Потоки уже завершились.
        }
        DfUtils.deregisterQuietly(this);
        Log.info(getLocalName(), "Завершил работу.");
    }

    /**
     * Состояние 1: ожидание запроса.
     */
    private class WaitingState extends SimpleBehaviour {
        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE));

        private boolean finished;

        @Override
        public void onStart() {
            finished = false;
            Log.info(getLocalName(), "Состояние WAITING: ожидаю REQUEST");
        }

        @Override
        public void action() {
            ACLMessage message = receive(template);
            if (message == null) {
                block();
                return;
            }
            if (startTask(message)) {
                finished = true;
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
     * Состояние 2: вычисление. Пока есть активные задачи, при необходимости
     * отвечаем REFUSE на новые запросы, а затем возвращаемся в WAITING.
     */
    private class ComputingState extends SimpleBehaviour {
        private final MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE));

        private boolean finished;

        @Override
        public void onStart() {
            finished = false;
            Log.info(getLocalName(), "Состояние COMPUTING: задач " + activeTasks.get());
        }

        @Override
        public void action() {
            if (activeTasks.get() == 0) {
                finished = true;
                return;
            }

            ACLMessage message = receive(template);
            if (message != null) {
                // Задача уже завершилась, пока сообщение ждало обработки:
                // это новый запрос, его нужно принять, а не отказывать.
                if (refuseWhileBusy && activeTasks.get() > 0) {
                    replyRefuse(message);
                } else {
                    startTask(message);
                }
            }

            if (activeTasks.get() == 0) {
                finished = true;
            } else {
                block(50);
            }
        }

        @Override
        public boolean done() {
            return finished;
        }

        @Override
        public int onEnd() {
            Log.info(getLocalName(), "Состояние COMPUTING завершено, возвращаюсь в WAITING");
            return 0;
        }
    }

    /**
     * Одноразовое поведение, которое выполняется в отдельном потоке и само
     * отправляет ответ координатору. Благодаря этому несколько координаторов
     * могут получить ответы одновременно.
     */
    private class SumTask extends OneShotBehaviour {
        private final ACLMessage request;
        private final int a;
        private final int b;

        private SumTask(ACLMessage request, int a, int b) {
            super(CalculatorAgent.this);
            this.request = request;
            this.a = a;
            this.b = b;
        }

        @Override
        public void action() {
            try {
                if (computeDelayMs > 0) {
                    Thread.sleep(computeDelayMs);
                }
                long sum = SumMath.rangeSum(a, b);
                ACLMessage reply = Messages.reply(request, ACLMessage.CONFIRM,
                        Protocol.SUM_LANGUAGE, String.valueOf(sum));
                send(reply);
                Log.info(getLocalName(), "CONFIRM " + SumMath.low(a, b) + ".." + SumMath.high(a, b)
                        + " = " + sum + " -> " + request.getSender().getLocalName());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Log.warn(getLocalName(), "Вычисление прервано");
            } finally {
                activeTasks.decrementAndGet();
            }
        }
    }
}

