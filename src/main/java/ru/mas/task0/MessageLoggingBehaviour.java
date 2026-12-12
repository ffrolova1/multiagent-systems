package ru.mas.task0;

import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;
import ru.mas.common.Messages;

/**
 * Задача 0, п. 8: поведение читает входящие сообщения и выводит в логгер
 * коммуникативный акт, отправителя и содержимое.
 */
public class MessageLoggingBehaviour extends CyclicBehaviour {

    private final Logger logger = Logger.getMyLogger(MessageLoggingBehaviour.class.getName());

    @Override
    public void action() {
        ACLMessage message = myAgent.receive();
        if (message == null) {
            block();
            return;
        }

        logger.info("Входящее сообщение: performative=" + Messages.performativeName(message.getPerformative())
                + ", sender=" + message.getSender().getLocalName()
                + ", content='" + message.getContent() + "'"
                + ", conversationId=" + message.getConversationId());
    }
}
