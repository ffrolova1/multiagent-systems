package ru.mas.task1;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Protocol;

/**
 * Задача 1и: агент-маячок в периферийном контейнере. Сообщает мобильному
 * агенту корректный {@link jade.core.Location} своего контейнера, чтобы тот
 * мог выполнить {@code doMove(...)}.
 */
public class BeaconAgent extends Agent {

    @Override
    protected void setup() {
        try {
            DfUtils.register(this, Protocol.SERVICE_MIGRATION_TARGET, getLocalName());
        } catch (FIPAException e) {
            Log.error(getLocalName(), "Не удалось зарегистрироваться в DF: " + e.getMessage());
        }

        Log.info(getLocalName(), "Маячок миграции готов в контейнере " + here().getName());

        addBehaviour(new CyclicBehaviour() {
            private final MessageTemplate template = MessageTemplate.and(
                    MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                    MessageTemplate.MatchLanguage(Protocol.MIGRATION_LANGUAGE));

            @Override
            public void action() {
                ACLMessage request = receive(template);
                if (request == null) {
                    block();
                    return;
                }

                try {
                    ACLMessage reply = request.createReply();
                    reply.setPerformative(ACLMessage.INFORM);
                    reply.setLanguage(Protocol.MIGRATION_LANGUAGE);
                    reply.setContent(here().getName());
                    reply.setContentObject(here());
                    send(reply);
                    Log.info(getLocalName(), "Отправил Location контейнера "
                            + here().getName() + " агенту " + request.getSender().getLocalName());
                } catch (Exception e) {
                    Log.error(getLocalName(), "Не удалось отправить Location: " + e.getMessage());
                }
            }
        });
    }

    @Override
    protected void takeDown() {
        DfUtils.deregisterQuietly(this);
    }
}

