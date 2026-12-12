package ru.mas.task2;

import ru.mas.common.DemoRunner;

/**
 * Задача 2а: одноранговая МАС — неориентированный граф из агентов.
 */
public final class Demo2a {

    private Demo2a() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            // Дерево: a1 -> a2 -> a5 и a1 -> a3 -> a6
            main.createNewAgent("a1", GraphNodeAgent.class.getName(), new Object[]{"a2", "a3"}).start();
            main.createNewAgent("a2", GraphNodeAgent.class.getName(), new Object[]{"a1", "a4", "a5"}).start();
            main.createNewAgent("a3", GraphNodeAgent.class.getName(), new Object[]{"a1", "a6"}).start();
            main.createNewAgent("a4", GraphNodeAgent.class.getName(), new Object[]{"a2"}).start();
            main.createNewAgent("a5", GraphNodeAgent.class.getName(), new Object[]{"a2"}).start();
            main.createNewAgent("a6", GraphNodeAgent.class.getName(), new Object[]{"a3"}).start();

            main.createNewAgent("client", GraphClientAgent.class.getName(),
                    new Object[]{"-entry=a1", "-target=a5", "-secondTarget=ghost",
                            "-delay=1500", "-once=true"}).start();
        });
    }
}
