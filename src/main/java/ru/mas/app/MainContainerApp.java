package ru.mas.app;

import jade.wrapper.AgentContainer;
import ru.mas.common.Cli;
import ru.mas.common.DemoRunner;
import ru.mas.common.Log;
import ru.mas.common.Platforms;
import ru.mas.task1.MigratingAgent;

/**
 * Задачи 1е/2б/1и: отдельный процесс с главным контейнером (RMA + DF + AMS).
 *
 * <p>Запускается в одном терминале, а {@link WorkerContainerApp} — во втором.
 * Именно так главный контейнер отделяется от контейнера с агентами.</p>
 *
 * <p>Аргументы: {@code -gui=true|false}, {@code -port=1099},
 * {@code -duration=0}, {@code -migrant=true} (для задачи 1и — запустить
 * мобильного агента в главном контейнере).</p>
 */
public final class MainContainerApp {

    private MainContainerApp() {
    }

    public static void main(String[] args) {
        Cli cli = Cli.of(args);
        boolean gui = cli.getBoolean("gui", true);
        int port = cli.getInt("port", 1099);
        long duration = cli.getLong("duration", 0);
        boolean migrant = cli.getBoolean("migrant", false);

        AgentContainer main = Platforms.startMain(gui, port);
        Log.info("MAIN", "Главный контейнер запущен. GUI=" + gui + ", port=" + port);

        if (migrant) {
            try {
                main.createNewAgent("migrant", MigratingAgent.class.getName(), new Object[0]).start();
                Log.info("MAIN", "Мобильный агент 'migrant' запущен в главном контейнере; "
                        + "ожидаю маячок в периферийном контейнере");
            } catch (Exception e) {
                Log.error("MAIN", "Не удалось запустить migrant: " + e.getMessage());
            }
        }

        if (duration > 0) {
            Thread stopper = new Thread(() -> {
                try {
                    Thread.sleep(duration);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                DemoRunner.shutdown();
            }, "main-stopper");
            stopper.setDaemon(true);
            stopper.start();
        }

        keepAlive();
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
