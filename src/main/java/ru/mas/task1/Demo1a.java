package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1а: координатор + 3 вычислителя, имена вычислителей передаются
 * координатору через аргументы.
 */
public final class Demo1a {

    private Demo1a() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, CalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=800"}).start();
            }
            main.createNewAgent("coordinator", CoordinatorAgent.class.getName(),
                    new Object[]{"-calculators=calc1,calc2,calc3"}).start();
            main.createNewAgent("customer", CustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=1500", "-once=true"}).start();
        });
    }
}
