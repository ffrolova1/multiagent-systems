package ru.mas.common;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.wrapper.AgentContainer;

/**
 * Запуск учебных демонстраций в одном JVM: главный контейнер + агенты.
 *
 * <p>По умолчанию GUI выключен, а демонстрация сама завершается через
 * {@code -duration} миллисекунд. Это удобно для проверки и для CI. Для ручного
 * изучения в RMA/Sniffer запускайте с {@code -gui=true}: тогда демо будет
 * работать до закрытия окна/остановки процесса.</p>
 */
public final class DemoRunner {

    public interface Setup {
        void setup(AgentContainer mainContainer) throws Exception;
    }

    private DemoRunner() {
    }

    public static void run(String[] args, Setup setup) {
        Cli cli = Cli.of(args);
        boolean gui = cli.getBoolean("gui", false);
        long duration = cli.getLong("duration", gui ? 0 : 18_000);
        int port = cli.getInt("port", 1099);

        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.GUI, String.valueOf(gui));
        profile.setParameter(Profile.LOCAL_PORT, String.valueOf(port));
        profile.setParameter(Profile.NO_MTP, "true");

        AgentContainer mainContainer = jade.core.Runtime.instance().createMainContainer(profile);
        Log.info("SYSTEM", "Главный контейнер запущен (GUI=" + gui + ", port=" + port + ")");

        try {
            setup.setup(mainContainer);
        } catch (Exception e) {
            Log.error("SYSTEM", "Не удалось запустить демонстрацию: " + e.getMessage());
            e.printStackTrace();
            shutdown();
        }

        if (duration > 0) {
            Log.info("SYSTEM", "Демонстрация будет остановлена через " + duration + " мс");
            Thread stopper = new Thread(() -> {
                try {
                    Thread.sleep(duration);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                Log.info("SYSTEM", "Остановка платформы JADE");
                shutdown();
            }, "demo-stopper");
            stopper.setDaemon(true);
            stopper.start();
        }

        // Главный поток не должен завершаться, пока работают агенты JADE.
        while (true) {
            try {
                Thread.sleep(1_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public static void shutdown() {
        try {
            jade.core.Runtime.instance().shutDown();
        } catch (Exception e) {
            Log.warn("SYSTEM", "Ошибка при остановке JADE: " + e.getMessage());
        }
        try {
            Thread.sleep(500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        System.exit(0);
    }
}
