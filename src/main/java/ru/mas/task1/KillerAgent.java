package ru.mas.task1;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;
import jade.core.behaviours.WakerBehaviour;
import jade.lang.acl.ACLMessage;
import ru.mas.common.Cli;
import ru.mas.common.DfUtils;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

import java.util.List;

/**
 * Задача 1з: агент, который через заданное время отправляет координатору
 * kill-switch. Нужен для демонстрации перевыборов и живучести заказчика.
 *
 * <p>Аргументы: {@code -delay=8000} (задержка), {@code -target=coordinator}
 * (имя координатора, необязательно), {@code -repeat=false} и
 * {@code -interval=15000} (повторные убийства).</p>
 */
public class KillerAgent extends Agent {

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        final long delay = cli.getLong("delay", 8_000);
        final String target = cli.get("target", null);
        final boolean repeat = cli.getBoolean("repeat", false);
        final long interval = cli.getLong("interval", 15_000);

        Log.info(getLocalName(), "Kill-switch агент: первое убийство через " + delay
                + " мс, target=" + (target == null ? "<любой>" : target) + ", repeat=" + repeat);

        addBehaviour(new WakerBehaviour(this, delay) {
            @Override
            protected void onWake() {
                killCoordinator(target);
                if (repeat) {
                    addBehaviour(new TickerBehaviour(KillerAgent.this, interval) {
                        @Override
                        protected void onTick() {
                            killCoordinator(target);
                        }
                    });
                } else {
                    doDelete();
                }
            }
        });
    }

    private void killCoordinator(String target) {
        List<AID> coordinators = DfUtils.search(this, Protocol.SERVICE_COORDINATOR);
        if (coordinators.isEmpty()) {
            Log.warn(getLocalName(), "Координатор не найден — убивать некого");
            return;
        }

        AID victim = coordinators.get(0);
        if (target != null) {
            victim = null;
            for (AID candidate : coordinators) {
                if (target.equals(candidate.getLocalName())) {
                    victim = candidate;
                    break;
                }
            }
            if (victim == null) {
                Log.warn(getLocalName(), "Координатор '" + target + "' не найден");
                return;
            }
        }

        ACLMessage kill = Messages.request(victim, Protocol.CONTROL_LANGUAGE,
                "shutdown", Messages.newConversationId("kill"));
        send(kill);
        Log.warn(getLocalName(), "KILL-SWITCH -> " + victim.getLocalName());
    }
}
