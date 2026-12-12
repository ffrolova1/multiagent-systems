package ru.mas.task1;

import jade.core.AID;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.wrapper.AgentController;
import jade.wrapper.ControllerException;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Protocol;

import java.util.List;

/**
 * Задача 1ж: отдельное поведение выборов координатора.
 *
 * <p>Используется упрощённый алгоритм Bully: координатором становится
 * вычислитель с лексикографически максимальным именем. Все агенты видят один и
 * тот же список в DF, поэтому решение детерминировано. Для наглядности
 * кандидат рассылает сообщение ELECTION (PROPOSE с именем), остальные отвечают
 * OK; после короткого окна выборов лидер создаёт агента-координатора, который
 * регистрируется в DF.</p>
 *
 * <p>Поведение также следит за живостью координатора: если он исчез из DF
 * (kill-switch), через некоторое время проводятся новые выборы (задача 1з).</p>
 */
public class ElectionBehaviour extends Behaviour {

    private static final long CHECK_PERIOD_MS = 2_000;
    private static final long ELECTION_WINDOW_MS = 900;
    private static final String COORDINATOR_NAME = "coordinator";

    private final CalculatorAgent calculator;

    private long lastCheck = 0;
    private long electionEnd = 0;
    private boolean electionInProgress = false;
    private boolean receivedOk = false;
    private String lastLoggedLeader;

    public ElectionBehaviour(CalculatorAgent calculator) {
        super(calculator);
        this.calculator = calculator;
    }

    @Override
    public void onStart() {
        Log.info(myAgent.getLocalName(), "Поведение выборов запущено (Bully, максимум имени)");
    }

    @Override
    public void action() {
        // Сначала разбираем сообщения выборов.
        ACLMessage electionMessage = myAgent.receive(
                MessageTemplate.MatchLanguage(Protocol.ELECTION_LANGUAGE));
        if (electionMessage != null) {
            handleElectionMessage(electionMessage);
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastCheck < CHECK_PERIOD_MS) {
            block(200);
            return;
        }
        lastCheck = now;

        AID coordinator = DfUtils.findOne(myAgent, Protocol.SERVICE_COORDINATOR);
        if (coordinator != null) {
            if (electionInProgress) {
                Log.info(myAgent.getLocalName(), "Выборы завершены: координатор "
                        + coordinator.getLocalName());
            }
            electionInProgress = false;
            lastLoggedLeader = null;
            block(200);
            return;
        }

        if (electionInProgress) {
            if (now < electionEnd) {
                block(150);
                return;
            }
            resolveElection();
            block(200);
            return;
        }

        startElectionIfLeader();
        block(200);
    }

    private void startElectionIfLeader() {
        List<AID> candidates = DfUtils.search(myAgent, Protocol.SERVICE_CALCULATOR);
        if (candidates.isEmpty()) {
            return;
        }

        String leader = candidates.stream()
                .map(AID::getLocalName)
                .max(String::compareTo)
                .orElse(myAgent.getLocalName());

        if (!leader.equals(myAgent.getLocalName())) {
            if (!leader.equals(lastLoggedLeader)) {
                Log.info(myAgent.getLocalName(), "Координатора нет. Лидер по выборам: " + leader);
                lastLoggedLeader = leader;
            }
            return;
        }

        electionInProgress = true;
        receivedOk = false;
        electionEnd = System.currentTimeMillis() + ELECTION_WINDOW_MS;

        Log.info(myAgent.getLocalName(), "Начинаю выборы: рассылаю ELECTION (кандидат "
                + myAgent.getLocalName() + ", кандидатов " + candidates.size() + ")");

        for (AID candidate : candidates) {
            if (candidate.equals(myAgent.getAID())) {
                continue;
            }
            ACLMessage claim = new ACLMessage(ACLMessage.PROPOSE);
            claim.setLanguage(Protocol.ELECTION_LANGUAGE);
            claim.setContent(myAgent.getLocalName());
            claim.addReceiver(candidate);
            myAgent.send(claim);
        }
    }

    private void resolveElection() {
        electionInProgress = false;

        List<AID> candidates = DfUtils.search(myAgent, Protocol.SERVICE_CALCULATOR);
        String leader = candidates.stream()
                .map(AID::getLocalName)
                .max(String::compareTo)
                .orElse(myAgent.getLocalName());

        if (!leader.equals(myAgent.getLocalName())) {
            Log.info(myAgent.getLocalName(), "Проиграл выборы (лидер " + leader
                    + "), ожидаю регистрацию координатора");
            return;
        }

        AID existing = DfUtils.findOne(myAgent, Protocol.SERVICE_COORDINATOR);
        if (existing != null) {
            Log.info(myAgent.getLocalName(), "Координатор уже есть: " + existing.getLocalName());
            return;
        }

        try {
            AgentController controller = myAgent.getContainerController().createNewAgent(
                    COORDINATOR_NAME,
                    CoordinatorAgent.class.getName(),
                    new Object[]{"-elected=true"});
            controller.start();
            Log.info(myAgent.getLocalName(), "ELECTION RESULT: я победил (OK=" + receivedOk
                    + "), создан координатор '" + COORDINATOR_NAME + "'");

            for (AID candidate : candidates) {
                if (candidate.equals(myAgent.getAID())) {
                    continue;
                }
                ACLMessage inform = new ACLMessage(ACLMessage.INFORM);
                inform.setLanguage(Protocol.ELECTION_LANGUAGE);
                inform.setContent("COORDINATOR:" + COORDINATOR_NAME);
                inform.addReceiver(candidate);
                myAgent.send(inform);
            }
        } catch (ControllerException e) {
            Log.warn(myAgent.getLocalName(), "Не удалось создать координатора ("
                    + e.getMessage() + "), повторю выборы позже");
        }
    }

    private void handleElectionMessage(ACLMessage message) {
        String content = message.getContent() == null ? "" : message.getContent().trim();
        int performative = message.getPerformative();

        if (performative == ACLMessage.PROPOSE) {
            Log.info(myAgent.getLocalName(), "ELECTION от " + message.getSender().getLocalName()
                    + ": кандидат " + content);
            int comparison = myAgent.getLocalName().compareTo(content);
            if (comparison < 0) {
                ACLMessage ok = message.createReply();
                ok.setPerformative(ACLMessage.INFORM);
                ok.setLanguage(Protocol.ELECTION_LANGUAGE);
                ok.setContent("OK");
                myAgent.send(ok);
            } else if (comparison > 0) {
                ACLMessage claim = new ACLMessage(ACLMessage.PROPOSE);
                claim.setLanguage(Protocol.ELECTION_LANGUAGE);
                claim.setContent(myAgent.getLocalName());
                claim.addReceiver(message.getSender());
                myAgent.send(claim);
            }
            return;
        }

        if (performative == ACLMessage.INFORM && content.equals("OK")) {
            receivedOk = true;
            Log.info(myAgent.getLocalName(), "Получен OK от " + message.getSender().getLocalName());
            return;
        }

        if (performative == ACLMessage.INFORM && content.startsWith("COORDINATOR:")) {
            Log.info(myAgent.getLocalName(), "Назначен координатор: "
                    + content.substring("COORDINATOR:".length()));
            electionInProgress = false;
        }
    }

    @Override
    public boolean done() {
        return false;
    }
}
