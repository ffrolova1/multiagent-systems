package ru.mas.common;

import jade.core.AID;
import jade.lang.acl.ACLMessage;

import java.util.UUID;

/**
 * Мелкие помощники для построения ACL-сообщений.
 */
public final class Messages {

    private Messages() {
    }

    public static String newConversationId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    public static ACLMessage request(AID receiver, String language, String content, String conversationId) {
        ACLMessage message = new ACLMessage(ACLMessage.REQUEST);
        message.addReceiver(receiver);
        message.setLanguage(language);
        message.setContent(content);
        message.setConversationId(conversationId);
        return message;
    }

    public static ACLMessage reply(ACLMessage request, int performative, String language, String content) {
        ACLMessage reply = request.createReply();
        reply.setPerformative(performative);
        if (language != null) {
            reply.setLanguage(language);
        }
        reply.setContent(content);
        return reply;
    }

    public static String text(ACLMessage message) {
        return message == null || message.getContent() == null ? "" : message.getContent().trim();
    }

    public static String performativeName(int performative) {
        String name = ACLMessage.getPerformative(performative);
        return name == null ? String.valueOf(performative) : name;
    }
}
