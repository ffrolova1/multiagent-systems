package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1в: демонстрация двух состояний и REFUSE во время вычисления.
 */
public final class Demo1c {

    private Demo1c() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            main.createNewAgent("calc1", CalculatorAgent.class.getName(),
                    new Object[]{"-computeDelayMs=4000", "-refuse=true"}).start();
            main.createNewAgent("coordinator", CoordinatorAgent.class.getName(),
                    new Object[]{"-calculators=calc1", "-computeTimeoutMs=10000"}).start();
            main.createNewAgent("probe", RefusalProbeAgent.class.getName(),
                    new Object[]{"-coordinator=coordinator", "-calculator=calc1"}).start();
        });
    }
}
