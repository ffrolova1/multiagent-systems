package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.proto.ContractNetInitiator;
import ru.mas.common.Cli;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

import java.util.List;
import java.util.Vector;

/**
 * Заказчик, работающий с координаторами по протоколу Contract Net (задача 1д).
 *
 * <p>Рассылает CFP, собирает PROPOSE, выбирает предложение с минимальной
 * стоимостью, отправляет ACCEPT_PROPOSAL и ждёт INFORM с результатом. Если
 * координатора нет в DF (например, идут перевыборы), попытка повторяется
 * через заданный интервал.</p>
 */
@SuppressWarnings("unchecked")
public class ContractNetCustomerAgent extends Agent {

    private int a = 1;
    private int b = 100;
    private int intervalMs = 5_000;
    private boolean once = true;
    private long responseTimeoutMs = 30_000;

    private volatile boolean inProgress = false;
    private long startedAt = 0;
    private ContractNetInitiator currentInitiator;
    private int attempt = 0;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        a = cli.getInt("a", 1);
        b = cli.getInt("b", 100);
        intervalMs = cli.getInt("interval", 5_000);
        once = cli.getBoolean("once", true);
        responseTimeoutMs = cli.getLong("timeoutMs", 30_000);

        Log.info(getLocalName(), "ContractNet-заказчик готов: [" + Math.min(a, b) + ";"
                + Math.max(a, b) + "], интервал " + intervalMs + " мс");

        addBehaviour(new TickerBehaviour(this, intervalMs) {
            @Override
            protected void onTick() {
                if (inProgress) {
                    if (System.currentTimeMillis() - startedAt > responseTimeoutMs) {
                        Log.warn(getLocalName(), "ContractNet-сессия зависла, перезапускаю");
                        if (currentInitiator != null) {
                            removeBehaviour(currentInitiator);
                        }
                        currentInitiator = null;
                        inProgress = false;
                    }
                    return;
                }
                startRound();
            }
        });
    }

    private void startRound() {
        List<AID> coordinators = DfUtils.search(this, Protocol.SERVICE_COORDINATOR);
        if (coordinators.isEmpty()) {
            Log.warn(getLocalName(), "Нет координаторов в DF для CFP, повторю позже");
            return;
        }

        attempt++;
        ACLMessage cfp = new ACLMessage(ACLMessage.CFP);
        cfp.setLanguage(Protocol.SUM_CN_LANGUAGE);
        cfp.setContent(Math.min(a, b) + "," + Math.max(a, b));
        cfp.setConversationId(Messages.newConversationId("cn"));
        for (AID coordinator : coordinators) {
            cfp.addReceiver(coordinator);
        }

        Log.info(getLocalName(), "CFP #" + attempt + " [" + Math.min(a, b) + ";"
                + Math.max(a, b) + "] -> " + coordinators.size() + " координатор(ов)");

        ContractNetInitiator initiator = new ContractNetInitiator(this, cfp) {
            @Override
            protected void handleAllResponses(Vector responses, Vector acceptances) {
                ACLMessage best = null;
                long bestCost = Long.MAX_VALUE;

                for (Object item : responses) {
                    ACLMessage response = (ACLMessage) item;
                    if (response.getPerformative() != ACLMessage.PROPOSE) {
                        Log.info(getLocalName(), "Ответ координатора: "
                                + Messages.performativeName(response.getPerformative())
                                + " от " + response.getSender().getLocalName());
                        continue;
                    }

                    long cost = parseCost(response);
                    Log.info(getLocalName(), "PROPOSE от " + response.getSender().getLocalName()
                            + " cost=" + cost);
                    if (cost < bestCost) {
                        best = response;
                        bestCost = cost;
                    }
                }

                if (best == null) {
                    Log.warn(getLocalName(), "Нет предложений, повторю CFP позже");
                    inProgress = false;
                    currentInitiator = null;
                    return;
                }

                ACLMessage accept = best.createReply();
                accept.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
                accept.setLanguage(Protocol.SUM_CN_LANGUAGE);
                accept.setContent(best.getContent());
                accept.setReplyWith(Messages.newConversationId("accept"));
                acceptances.add(accept);
                Log.info(getLocalName(), "ACCEPT_PROPOSAL -> " + best.getSender().getLocalName()
                        + " (cost=" + bestCost + ")");
            }

            @Override
            protected void handleAllResultNotifications(Vector notifications) {
                boolean success = false;
                Log.info(getLocalName(), "ContractNet: получено уведомлений: " + notifications.size());
                for (Object item : notifications) {
                    ACLMessage notification = (ACLMessage) item;
                    if (notification.getPerformative() == ACLMessage.INFORM) {
                        Log.info(getLocalName(), "CONTRACTNET RESULT=" + Messages.text(notification)
                                + " от " + notification.getSender().getLocalName());
                        success = true;
                    } else {
                        Log.warn(getLocalName(), "ContractNet: "
                                + Messages.performativeName(notification.getPerformative())
                                + " от " + notification.getSender().getLocalName()
                                + ": " + Messages.text(notification));
                    }
                }
                inProgress = false;
                currentInitiator = null;
                if (success && once) {
                    doDelete();
                }
            }
        };

        currentInitiator = initiator;
        inProgress = true;
        startedAt = System.currentTimeMillis();
        addBehaviour(initiator);
    }

    private static long parseCost(ACLMessage message) {
        String cost = message.getUserDefinedParameter("cost");
        if (cost == null) {
            return 0;
        }
        try {
            return Long.parseLong(cost);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
