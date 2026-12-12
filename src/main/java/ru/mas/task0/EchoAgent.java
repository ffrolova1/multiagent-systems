package ru.mas.task0;

import jade.core.Agent;
import jade.lang.acl.ACLMessage;
import ru.mas.common.Log;
import ru.mas.common.Messages;

/**
 * Вспомогательный агент-эхо: отвечает на любое входящее сообщение, чтобы в
 * Sniffer было видно двусторонний диалог. Удобно для задачи 0.
 */
public class EchoAgent extends Agent {

    @Override
    protected void setup() {
        Log.info(getLocalName(), "Эхо-агент готов.");
        addBehaviour(new jade.core.behaviours.CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage message = myAgent.receive();
                if (message == null) {
                    block();
                    return;
                }
                Log.info(getLocalName(), "Получено " + Messages.performativeName(message.getPerformative())
                        + " от " + message.getSender().getLocalName()
                        + ": " + message.getContent());
                ACLMessage reply = message.createReply();
                reply.setPerformative(ACLMessage.CONFIRM);
                reply.setContent("echo: " + message.getContent());
                send(reply);
            }
        });
    }
}
