package ru.mas.task0;

import jade.core.Agent;
import ru.mas.common.Log;

/**
 * Простейший агент из задачи 0.
 *
 * <p>Запускается и из {@link Main}, и вручную через RMA: имя класса
 * {@code ru.mas.task0.HelloAgent}, имя агента любое (например, {@code hello2}).</p>
 */
public class HelloAgent extends Agent {

    @Override
    protected void setup() {
        Log.info(getLocalName(), "Агент создан. Добавляю приветственное поведение и чтение сообщений.");
        addBehaviour(new HelloBehaviour(this));
        addBehaviour(new MessageLoggingBehaviour());
    }

    @Override
    protected void takeDown() {
        Log.info(getLocalName(), "Агент завершил работу.");
    }
}
