package ru.mas.task0;

import jade.core.Agent;
import jade.core.behaviours.OneShotBehaviour;
import jade.util.Logger;

/**
 * Задача 0, п. 5: простейшее поведение. Внутри создаётся экземпляр
 * {@link jade.util.Logger}, через который выводится имя агента.
 */
public class HelloBehaviour extends OneShotBehaviour {

    private final Logger logger = Logger.getMyLogger(HelloBehaviour.class.getName());

    public HelloBehaviour(Agent agent) {
        super(agent);
    }

    @Override
    public void action() {
        logger.info("Привет! Меня зовут " + myAgent.getLocalName()
                + ", я работаю в контейнере " + myAgent.here().getName());
    }
}
