package ru.mas.task1;

import ru.mas.common.Cli;
import ru.mas.common.DemoRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Задача 1з: kill-switch координатора, дерегистрация из DF, перевыборы и
 * продолжение работы заказчика.
 *
 * <p>Сценарий: три вычислителя выбирают координатора, заказчик периодически
 * отправляет запросы, через 9 секунд KillerAgent убивает координатора. После
 * этого вычислители проводят новые выборы, а заказчик, переждав таймаут,
 * получает ответ уже от нового координатора.</p>
 */
public final class Demo1z {

    private Demo1z() {
    }

    public static void main(String[] args) {
        // Для демонстрации перевыборов нужно больше времени, чем для остальных
        // демо: kill-switch срабатывает на 9-й секунде.
        List<String> effective = new ArrayList<>(Arrays.asList(args));
        Cli cli = Cli.of(args);
        if (!cli.has("duration")) {
            effective.add("-duration=30000");
        }

        DemoRunner.run(effective.toArray(new String[0]), main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, ElectiveCalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=800"}).start();
            }
            main.createNewAgent("customer", CustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=3000", "-once=false",
                            "-timeoutMs=5000"}).start();
            main.createNewAgent("killer", KillerAgent.class.getName(),
                    new Object[]{"-delay=9000", "-target=coordinator"}).start();
        });
    }
}
