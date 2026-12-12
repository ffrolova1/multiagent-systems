package ru.mas.task1;

import jade.core.Agent;
import ru.mas.common.Log;

/**
 * Задача 1и: агент запускается в главном контейнере и мигрирует в периферийный
 * контейнер, где находится {@link BeaconAgent}.
 */
public class MigratingAgent extends Agent {

    @Override
    protected void setup() {
        Log.info(getLocalName(), "Стартовал в контейнере " + here().getName()
                + ", ищу маячок для миграции");
        addBehaviour(new MigrationBehaviour(this));
    }

    @Override
    protected void beforeMove() {
        Log.info(getLocalName(), "beforeMove: покидаю контейнер " + here().getName());
    }

    @Override
    protected void afterMove() {
        Log.info(getLocalName(), "afterMove: успешно прибыл в контейнер " + here().getName()
                + ". Миграция завершена.");
    }

    @Override
    protected void takeDown() {
        Log.info(getLocalName(), "Мобильный агент завершил работу в " + here().getName());
    }
}
