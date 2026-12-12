package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.Location;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

/**
 * Задача 1и: поведение миграции. Находит маячок в DF, запрашивает у него
 * {@link Location} и выполняет {@code doMove}. doMove асинхронный, поэтому
 * успешность проверяется в {@link MigratingAgent#afterMove()}.
 */
public class MigrationBehaviour extends Behaviour {

    private static final int STATE_FIND = 0;
    private static final int STATE_WAIT = 1;
    private static final int STATE_MOVING = 2;

    private int state = STATE_FIND;
    private String conversationId;
    private long requestSentAt;

    public MigrationBehaviour(Agent agent) {
        super(agent);
    }

    @Override
    public void action() {
        if (state == STATE_FIND) {
            AID beacon = DfUtils.findOne(myAgent, Protocol.SERVICE_MIGRATION_TARGET);
            if (beacon == null) {
                block(500);
                return;
            }

            conversationId = Messages.newConversationId("migration");
            ACLMessage request = Messages.request(beacon, Protocol.MIGRATION_LANGUAGE,
                    "where-are-you", conversationId);
            myAgent.send(request);
            requestSentAt = System.currentTimeMillis();
            state = STATE_WAIT;
            Log.info(myAgent.getLocalName(), "Запросил Location у маячка "
                    + beacon.getLocalName());
            return;
        }

        if (state == STATE_WAIT) {
            ACLMessage reply = myAgent.receive(MessageTemplate.and(
                    MessageTemplate.MatchLanguage(Protocol.MIGRATION_LANGUAGE),
                    MessageTemplate.MatchConversationId(conversationId)));

            if (reply == null) {
                if (System.currentTimeMillis() - requestSentAt > 5_000) {
                    Log.warn(myAgent.getLocalName(), "Маячок не ответил, повторяю запрос");
                    state = STATE_FIND;
                }
                block(200);
                return;
            }

            try {
                Object content = reply.getContentObject();
                if (!(content instanceof Location)) {
                    Log.warn(myAgent.getLocalName(), "В ответе нет Location: " + content);
                    state = STATE_FIND;
                    return;
                }
                Location destination = (Location) content;
                Log.info(myAgent.getLocalName(), "Получен Location '" + destination.getName()
                        + "', вызываю doMove");
                state = STATE_MOVING;
                myAgent.doMove(destination);
            } catch (Exception e) {
                Log.error(myAgent.getLocalName(), "Не удалось выполнить миграцию: " + e.getMessage());
                state = STATE_FIND;
            }
        }
    }

    @Override
    public boolean done() {
        return state == STATE_MOVING;
    }
}
