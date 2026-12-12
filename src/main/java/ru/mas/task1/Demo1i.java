package ru.mas.task1;

import jade.wrapper.AgentContainer;
import ru.mas.common.Cli;
import ru.mas.common.DemoRunner;
import ru.mas.common.Log;
import ru.mas.common.Platforms;

/**
 * Задача 1и: агент запускается в главном контейнере и мигрирует в
 * периферийный контейнер.
 *
 * <p>Демонстрация в одном JVM создаёт оба контейнера: так проще запустить одной
 * командой. Для честного разделения процессов используйте
 * {@code MainContainerApp -migrant=true} и
 * {@code WorkerContainerApp -mode=beacon} (см. README).</p>
 */
public final class Demo1i {

    private Demo1i() {
    }

    public static void main(String[] args) {
        Cli cli = Cli.of(args);
        boolean gui = cli.getBoolean("gui", false);
        int port = cli.getInt("port", 1099);
        long duration = cli.getLong("duration", gui ? 0 : 12_000);

        AgentContainer main = Platforms.startMain(gui, port);
        AgentContainer worker = Platforms.startWorker("worker", "localhost", port);

        try {
            worker.createNewAgent("beacon", BeaconAgent.class.getName(), new Object[0]).start();
            main.createNewAgent("migrant", MigratingAgent.class.getName(), new Object[0]).start();
            Log.info("DEMO-1i", "Агент migrant запущен в главном контейнере и должен "
                    + "мигрировать в worker");
        } catch (Exception e) {
            Log.error("DEMO-1i", "Ошибка запуска агентов: " + e.getMessage());
            e.printStackTrace();
        }

        if (duration > 0) {
            Thread stopper = new Thread(() -> {
                try {
                    Thread.sleep(duration);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                Log.info("DEMO-1i", "Остановка платформы");
                DemoRunner.shutdown();
            }, "demo1i-stopper");
            stopper.setDaemon(true);
            stopper.start();
        }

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
