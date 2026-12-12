package ru.mas.task2;

import ru.mas.common.DemoRunner;

/**
 * Задача 2в: тот же алгоритм на циклическом графе.
 *
 * <p>Цикл: a1-a2-a4-a3-a1. Защита от зацикливания — проверка пути и множества
 * уже обработанных searchId.</p>
 */
public final class Demo2v {

    private Demo2v() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            main.createNewAgent("a1", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();
            main.createNewAgent("a2", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4"}).start();
            main.createNewAgent("a3", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4"}).start();
            main.createNewAgent("a4", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();

            main.createNewAgent("client", GraphClientAgent.class.getName(),
                    new Object[]{"-entry=a1", "-target=a4", "-delay=1500", "-once=true"}).start();
        });
    }
}
