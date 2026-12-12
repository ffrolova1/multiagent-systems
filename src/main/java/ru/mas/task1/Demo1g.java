package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1г: вычислители выполняют вычисление одноразовым поведением в
 * отдельном потоке и одновременно обслуживают двух координаторов.
 *
 * <p>Ключевой параметр — {@code -refuse=false}: вычислитель не отказывает, пока
 * занят, а запускает ещё одну параллельную задачу. В логах видно два START с
 * разными координаторами и activeTasks=2.</p>
 */
public final class Demo1g {

    private Demo1g() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, CalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=2500", "-refuse=false"}).start();
            }
            main.createNewAgent("coordinator-1", CoordinatorAgent.class.getName(),
                    new Object[0]).start();
            main.createNewAgent("coordinator-2", CoordinatorAgent.class.getName(),
                    new Object[0]).start();

            main.createNewAgent("customer-1", CustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=4000", "-once=false",
                            "-coordinator=coordinator-1", "-timeoutMs=10000"}).start();
            main.createNewAgent("customer-2", CustomerAgent.class.getName(),
                    new Object[]{"-a=200", "-b=300", "-interval=4000", "-once=false",
                            "-coordinator=coordinator-2", "-timeoutMs=10000"}).start();
        });
    }
}
