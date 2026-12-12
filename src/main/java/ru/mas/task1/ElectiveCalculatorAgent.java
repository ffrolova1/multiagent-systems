package ru.mas.task1;

/**
 * Вычислитель с поведением выборов координатора (задачи 1ж и 1з).
 *
 * <p>Запускается без координатора. Через некоторое время вычислители сами
 * выбирают лидера, и он создаёт агента {@link CoordinatorAgent}, который
 * регистрируется в DF. Если координатор убит, выборы повторяются.</p>
 */
public class ElectiveCalculatorAgent extends CalculatorAgent {

    @Override
    protected void setup() {
        super.setup();
        addBehaviour(new ElectionBehaviour(this));
    }
}
