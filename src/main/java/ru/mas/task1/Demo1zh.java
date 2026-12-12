package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1ж: вычислители запускаются без координатора, проводят выборы,
 * назначенный координатор регистрируется в DF, заказчик находит его там.
 */
public final class Demo1zh {

    private Demo1zh() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, ElectiveCalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=900"}).start();
            }
            main.createNewAgent("customer", CustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=3000", "-once=true"}).start();
        });
    }
}
