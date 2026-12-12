package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1б: координатор получает имена вычислителей из DF и периодически
 * обновляет список.
 */
public final class Demo1b {

    private Demo1b() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, CalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=800"}).start();
            }
            // Без -calculators: список берётся из DF и обновляется каждые 2 с.
            main.createNewAgent("coordinator", CoordinatorAgent.class.getName(),
                    new Object[0]).start();
            main.createNewAgent("customer", CustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=2500", "-once=true"}).start();
        });
    }
}
