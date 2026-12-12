package ru.mas.common;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.wrapper.AgentContainer;

/**
 * Создание главного и периферийного контейнеров JADE.
 *
 * <p>Используется в задачах 1е/2б, когда главный контейнер и контейнер с
 * агентами должны быть разными процессами.</p>
 */
public final class Platforms {

    private Platforms() {
    }

    public static AgentContainer startMain(boolean gui, int port) {
        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.GUI, String.valueOf(gui));
        profile.setParameter(Profile.LOCAL_PORT, String.valueOf(port));
        profile.setParameter(Profile.NO_MTP, "true");

        AgentContainer container = jade.core.Runtime.instance().createMainContainer(profile);
        Log.info("MAIN", "Главный контейнер готов (порт " + port + ")");
        return container;
    }

    public static AgentContainer startWorker(String name, String host, int port) {
        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.MAIN_HOST, host);
        profile.setParameter(Profile.MAIN_PORT, String.valueOf(port));
        profile.setParameter(Profile.CONTAINER_NAME, name);
        profile.setParameter(Profile.NO_MTP, "true");

        AgentContainer container = jade.core.Runtime.instance().createAgentContainer(profile);
        Log.info("WORKER", "Периферийный контейнер '" + name + "' подключён к " + host + ":" + port);
        return container;
    }
}
