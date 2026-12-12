package ru.mas.task0;

import ru.mas.common.Cli;
import ru.mas.common.DemoRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Задача 0: главный контейнер с GUI + агенты, добавленные из кода.
 *
 * <p>Запуск из IDE: {@code ru.mas.task0.Main}. По умолчанию открывается RMA.
 * Для автоматической проверки без окна:
 * {@code java -cp ... ru.mas.task0.Main -gui=false -duration=5000}.</p>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        List<String> effective = new ArrayList<>(Arrays.asList(args));
        Cli cli = Cli.of(args);

        // Для задачи 0 GUI — основной сценарий, поэтому включаем его по умолчанию.
        if (!cli.has("gui")) {
            effective.add("-gui=true");
        }

        DemoRunner.run(effective.toArray(new String[0]), mainContainer -> {
            mainContainer.createNewAgent("hello", HelloAgent.class.getName(), new Object[0]).start();
            mainContainer.createNewAgent("echo", EchoAgent.class.getName(), new Object[0]).start();
        });
    }
}
