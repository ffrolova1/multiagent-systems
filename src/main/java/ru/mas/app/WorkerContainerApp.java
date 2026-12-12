package ru.mas.app;

import jade.wrapper.AgentContainer;
import ru.mas.common.Cli;
import ru.mas.common.DemoRunner;
import ru.mas.common.Log;
import ru.mas.common.Platforms;
import ru.mas.task1.BeaconAgent;
import ru.mas.task1.CalculatorAgent;
import ru.mas.task1.CoordinatorAgent;
import ru.mas.task1.CustomerAgent;
import ru.mas.task2.GraphClientAgent;
import ru.mas.task2.GraphNodeAgent;

/**
 * Задачи 1е/2б: отдельный процесс с периферийным контейнером, который
 * подключается к главному и создаёт в себе агентов.
 *
 * <p>Режимы: {@code -mode=sum} (задача 1е), {@code -mode=graph} (задача 2б),
 * {@code -mode=beacon} (задача 1и).</p>
 */
public final class WorkerContainerApp {

    private WorkerContainerApp() {
    }

    public static void main(String[] args) {
        Cli cli = Cli.of(args);
        String mode = cli.get("mode", "sum");
        String name = cli.get("name", "worker");
        String host = cli.get("host", "localhost");
        int port = cli.getInt("port", 1099);
        long duration = cli.getLong("duration", 0);

        AgentContainer worker = Platforms.startWorker(name, host, port);

        try {
            switch (mode.toLowerCase()) {
                case "sum" -> startSumAgents(worker);
                case "graph" -> startGraphAgents(worker, cli.get("graph", "tree"));
                case "beacon" -> startBeacon(worker);
                default -> Log.error("WORKER", "Неизвестный режим: " + mode
                        + " (ожидается sum|graph|beacon)");
            }
        } catch (Exception e) {
            Log.error("WORKER", "Ошибка создания агентов: " + e.getMessage());
            e.printStackTrace();
        }

        if (duration > 0) {
            Thread stopper = new Thread(() -> {
                try {
                    Thread.sleep(duration);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                DemoRunner.shutdown();
            }, "worker-stopper");
            stopper.setDaemon(true);
            stopper.start();
        }

        keepAlive();
    }

    private static void startSumAgents(AgentContainer container) throws Exception {
        for (int i = 1; i <= 3; i++) {
            container.createNewAgent("calc" + i, CalculatorAgent.class.getName(),
                    new Object[]{"-computeDelayMs=800"}).start();
        }
        container.createNewAgent("coordinator", CoordinatorAgent.class.getName(),
                new Object[0]).start();
        container.createNewAgent("customer", CustomerAgent.class.getName(),
                new Object[]{"-a=1", "-b=100", "-interval=3000", "-once=false"}).start();
        Log.info("WORKER", "В контейнере созданы 3 вычислителя, координатор и заказчик");
    }

    private static void startGraphAgents(AgentContainer container, String graph) throws Exception {
        if ("cycle".equalsIgnoreCase(graph)) {
            container.createNewAgent("a1", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();
            container.createNewAgent("a2", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4"}).start();
            container.createNewAgent("a3", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4"}).start();
            container.createNewAgent("a4", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();
            container.createNewAgent("client", GraphClientAgent.class.getName(),
                    new Object[]{"-entry=a1", "-target=a4", "-delay=2000", "-once=false"}).start();
        } else {
            container.createNewAgent("a1", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();
            container.createNewAgent("a2", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4", "a5"}).start();
            container.createNewAgent("a3", GraphNodeAgent.class.getName(), new Object[]{"a1", "a6"}).start();
            container.createNewAgent("a4", GraphNodeAgent.class.getName(), new Object[]{"a2"}).start();
            container.createNewAgent("a5", GraphNodeAgent.class.getName(), new Object[]{"a2"}).start();
            container.createNewAgent("a6", GraphNodeAgent.class.getName(), new Object[]{"a3"}).start();
            container.createNewAgent("client", GraphClientAgent.class.getName(),
                    new Object[]{"-entry=a1", "-target=a5", "-secondTarget=ghost",
                            "-delay=2000", "-once=false"}).start();
        }
        Log.info("WORKER", "В контейнере создан граф (" + graph + ") и клиент");
    }

    private static void startBeacon(AgentContainer container) throws Exception {
        container.createNewAgent("beacon", BeaconAgent.class.getName(), new Object[0]).start();
        Log.info("WORKER", "В контейнере создан маячок миграции");
    }

    private static void keepAlive() {
        while (true) {
            try {
                Thread.sleep(1_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
