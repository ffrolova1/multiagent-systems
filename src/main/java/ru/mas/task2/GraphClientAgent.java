package ru.mas.task2;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.Cli;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

/**
 * Клиент задачи 2: просит входной узел найти маршрут до целевого агента.
 * Печатает полученный маршрут или сообщение об отсутствии пути.
 */
public class GraphClientAgent extends Agent {

    private String entry = "a1";
    private String target = "a4";
    private String secondTarget;
    private long startDelayMs = 1_500;
    private boolean once = true;

    private String currentConversationId;
    private String currentTarget;
    private boolean secondSent = false;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        entry = cli.get("entry", "a1");
        target = cli.get("target", "a4");
        secondTarget = cli.get("secondTarget", null);
        startDelayMs = cli.getLong("delay", 1_500);
        once = cli.getBoolean("once", true);

        Log.info(getLocalName(), "Клиент графа: entry=" + entry + ", target=" + target
                + (secondTarget == null ? "" : ", secondTarget=" + secondTarget));

        addBehaviour(new CyclicBehaviour() {
            private final MessageTemplate template = MessageTemplate.and(
                    MessageTemplate.MatchLanguage(Protocol.ROUTE_LANGUAGE),
                    MessageTemplate.or(
                            MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                            MessageTemplate.or(
                                    MessageTemplate.MatchPerformative(ACLMessage.DISCONFIRM),
                                    MessageTemplate.MatchPerformative(ACLMessage.FAILURE))));

            @Override
            public void action() {
                ACLMessage message = receive(template);
                if (message == null) {
                    block(200);
                    return;
                }
                if (currentConversationId != null
                        && !currentConversationId.equals(message.getConversationId())) {
                    return;
                }

                if (message.getPerformative() == ACLMessage.CONFIRM) {
                    String route = Messages.text(message).replace("\n", " -> ");
                    Log.info(getLocalName(), "ROUTE_FOUND: " + route
                            + " (узлов: " + Messages.text(message).split("\n").length + ")");
                    maybeSendSecond();
                } else {
                    Log.warn(getLocalName(), "ROUTE_NOT_FOUND до '" + currentTarget + "': "
                            + Messages.text(message));
                    maybeSendSecond();
                }
            }
        });

        addBehaviour(new WakerBehaviour(this, startDelayMs) {
            @Override
            protected void onWake() {
                sendQuery(target);
            }
        });
    }

    private void maybeSendSecond() {
        if (secondTarget != null && !secondSent) {
            secondSent = true;
            addBehaviour(new WakerBehaviour(GraphClientAgent.this, 700) {
                @Override
                protected void onWake() {
                    sendQuery(secondTarget);
                }
            });
            return;
        }
        if (once) {
            doDelete();
        }
    }

    private void sendQuery(String destination) {
        currentTarget = destination;
        currentConversationId = Messages.newConversationId("route");
        ACLMessage request = Messages.request(new AID(entry, AID.ISLOCALNAME),
                Protocol.ROUTE_LANGUAGE, destination, currentConversationId);
        send(request);
        Log.info(getLocalName(), "REQUEST маршрута '" + destination + "' -> " + entry);
    }
}
