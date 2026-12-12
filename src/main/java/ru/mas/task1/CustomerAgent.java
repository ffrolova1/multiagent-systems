package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.Cli;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

import java.util.List;

/**
 * Агент-заказчик задачи 1.
 *
 * <p>Ищет координатора в DF, отправляет ему REQUEST {@code sum} с диапазоном
 * {@code A,B}, печатает результат и, если нужно, повторяет запрос. Именно этот
 * агент демонстрирует задачи 1г (работа с несколькими координаторами),
 * 1ж (поиск назначенного координатора в DF) и 1з (работа после перевыборов и
 * kill-switch).</p>
 *
 * <p>Аргументы:</p>
 * <ul>
 *   <li>{@code -a=1 -b=100} — диапазон;</li>
 *   <li>{@code -interval=3000} — период повторения запросов;</li>
 *   <li>{@code -once=true} — завершиться после первого успешного ответа;</li>
 *   <li>{@code -coordinator=coordinator-1} — обратиться к конкретному
 *       координатору, иначе берётся первый найденный в DF;</li>
 *   <li>{@code -timeoutMs=12000} — таймаут ожидания ответа.</li>
 * </ul>
 */
public class CustomerAgent extends Agent {

    private int a = 1;
    private int b = 100;
    private int intervalMs = 3_000;
    private long timeoutMs = 12_000;
    private boolean once = true;
    private String preferredCoordinator;

    private volatile boolean waiting = false;
    private volatile long requestSentAt = 0;
    private volatile String currentConversationId;
    private int requestNumber = 0;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        a = cli.getInt("a", 1);
        b = cli.getInt("b", 100);
        intervalMs = cli.getInt("interval", 3_000);
        timeoutMs = cli.getLong("timeoutMs", 12_000);
        once = cli.getBoolean("once", true);
        preferredCoordinator = cli.get("coordinator", null);

        Log.info(getLocalName(), "Заказчик готов: диапазон [" + Math.min(a, b) + ";" + Math.max(a, b)
                + "], интервал " + intervalMs + " мс, once=" + once
                + (preferredCoordinator == null ? "" : ", координатор=" + preferredCoordinator));

        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage message = receive(MessageTemplate.and(
                        MessageTemplate.MatchLanguage(Protocol.SUM_LANGUAGE),
                        MessageTemplate.or(
                                MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                                MessageTemplate.or(
                                        MessageTemplate.MatchPerformative(ACLMessage.REFUSE),
                                        MessageTemplate.MatchPerformative(ACLMessage.FAILURE)))));

                if (message == null) {
                    block(200);
                    return;
                }
                if (currentConversationId != null
                        && !currentConversationId.equals(message.getConversationId())) {
                    return;
                }

                int performative = message.getPerformative();
                if (performative == ACLMessage.CONFIRM) {
                    Log.info(getLocalName(), "RESULT=" + Messages.text(message)
                            + " от " + message.getSender().getLocalName()
                            + " (запрос #" + requestNumber + ")");
                    waiting = false;
                    if (once) {
                        doDelete();
                    }
                } else {
                    Log.warn(getLocalName(), Messages.performativeName(performative)
                            + " от " + message.getSender().getLocalName()
                            + ": " + Messages.text(message));
                    waiting = false;
                }
            }
        });

        addBehaviour(new TickerBehaviour(this, intervalMs) {
            @Override
            protected void onTick() {
                if (waiting) {
                    if (System.currentTimeMillis() - requestSentAt > timeoutMs) {
                        Log.warn(getLocalName(), "Таймаут ответа координатора, повторяю запрос");
                        waiting = false;
                    } else {
                        return;
                    }
                }

                AID coordinator = findCoordinator();
                if (coordinator == null) {
                    Log.warn(getLocalName(), "Координатор не найден в DF, жду выборов/запуска");
                    return;
                }

                requestNumber++;
                currentConversationId = Messages.newConversationId("customer");
                ACLMessage request = Messages.request(coordinator, Protocol.SUM_LANGUAGE,
                        a + "," + b, currentConversationId);
                send(request);
                waiting = true;
                requestSentAt = System.currentTimeMillis();

                Log.info(getLocalName(), "REQUEST #" + requestNumber + " [" + Math.min(a, b)
                        + ";" + Math.max(a, b) + "] -> " + coordinator.getLocalName());
            }
        });
    }

    private AID findCoordinator() {
        List<AID> coordinators = DfUtils.search(this, Protocol.SERVICE_COORDINATOR);
        if (coordinators.isEmpty()) {
            return null;
        }
        if (preferredCoordinator != null) {
            for (AID candidate : coordinators) {
                if (preferredCoordinator.equals(candidate.getLocalName())) {
                    return candidate;
                }
            }
            return null;
        }
        return coordinators.get(0);
    }
}
