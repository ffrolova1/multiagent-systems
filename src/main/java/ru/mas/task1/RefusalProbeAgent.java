package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import ru.mas.common.Cli;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

/**
 * Задача 1в: автоматическая демонстрация REFUSE.
 *
 * <p>Пока координатор и вычислитель заняты длинным вычислением, агент-проба
 * отправляет им ещё по одному запросу и печатает полученные отказы.</p>
 */
public class RefusalProbeAgent extends Agent {

    private boolean coordinatorRefused = false;
    private boolean calculatorRefused = false;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        String coordinatorName = cli.get("coordinator", "coordinator");
        String calculatorName = cli.get("calculator", "calc1");

        AID coordinator = new AID(coordinatorName, AID.ISLOCALNAME);
        AID calculator = new AID(calculatorName, AID.ISLOCALNAME);

        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage message = receive();
                if (message == null) {
                    block(200);
                    return;
                }

                int performative = message.getPerformative();
                Log.info(getLocalName(), "PROBE RESPONSE " + Messages.performativeName(performative)
                        + " от " + message.getSender().getLocalName()
                        + ": " + Messages.text(message));

                if (performative == ACLMessage.REFUSE) {
                    if ("coordinator".equals(message.getSender().getLocalName())) {
                        coordinatorRefused = true;
                    }
                    if (calculatorName.equals(message.getSender().getLocalName())) {
                        calculatorRefused = true;
                    }
                }
            }
        });

        addBehaviour(new WakerBehaviour(this, 1_200) {
            @Override
            protected void onWake() {
                sendRequest(coordinator, "1,100", "probe-busy-1");
                Log.info(getLocalName(), "Длинный REQUEST -> координатору (займёт ~4 с)");
            }
        });

        addBehaviour(new WakerBehaviour(this, 1_700) {
            @Override
            protected void onWake() {
                sendRequest(coordinator, "1,10", "probe-busy-2");
                Log.info(getLocalName(), "Повторный REQUEST -> занятому координатору");
            }
        });

        addBehaviour(new WakerBehaviour(this, 1_900) {
            @Override
            protected void onWake() {
                sendRequest(calculator, "1,10", "probe-busy-3");
                Log.info(getLocalName(), "Повторный REQUEST -> занятому вычислителю");
            }
        });

        addBehaviour(new WakerBehaviour(this, 7_500) {
            @Override
            protected void onWake() {
                Log.info(getLocalName(), "ИТОГ 1в: REFUSE от координатора=" + coordinatorRefused
                        + ", REFUSE от вычислителя=" + calculatorRefused);
                doDelete();
            }
        });
    }

    private void sendRequest(AID receiver, String content, String prefix) {
        ACLMessage request = Messages.request(receiver, Protocol.SUM_LANGUAGE, content,
                Messages.newConversationId(prefix));
        send(request);
    }
}
