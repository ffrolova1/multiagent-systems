package ru.mas.task1;

import ru.mas.common.DemoRunner;

/**
 * Задача 1д: взаимодействие заказчика и координатора через Contract Net.
 *
 * <p>Заказчик рассылает CFP, координатор отвечает PROPOSE, заказчик выбирает
 * лучшее предложение, отправляет ACCEPT_PROPOSAL и получает INFORM с суммой.</p>
 */
public final class Demo1d {

    private Demo1d() {
    }

    public static void main(String[] args) {
        DemoRunner.run(args, main -> {
            for (int i = 1; i <= 3; i++) {
                main.createNewAgent("calc" + i, CalculatorAgent.class.getName(),
                        new Object[]{"-computeDelayMs=900"}).start();
            }
            main.createNewAgent("coordinator", CoordinatorAgent.class.getName(),
                    new Object[0]).start();
            main.createNewAgent("cn-customer", ContractNetCustomerAgent.class.getName(),
                    new Object[]{"-a=1", "-b=100", "-interval=3000", "-once=true"}).start();
        });
    }
}
