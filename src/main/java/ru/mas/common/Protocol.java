package ru.mas.common;

/**
 * Общие константы протоколов: имена языков FIPA ACL, типы сервисов DF,
 * названия коммуникативных актов и т.п.
 */
public final class Protocol {

    private Protocol() {
    }

    // Задача 1: суммирование
    public static final String SUM_LANGUAGE = "sum";
    public static final String SUM_CN_LANGUAGE = "sum-cn";
    public static final String CONTROL_LANGUAGE = "control";
    public static final String ELECTION_LANGUAGE = "election";

    public static final String SERVICE_CALCULATOR = "sum-calculation";
    public static final String SERVICE_COORDINATOR = "sum-coordination";
    public static final String SERVICE_ELECTION = "sum-election";

    // Задача 2: маршруты в графе
    public static final String ROUTE_LANGUAGE = "route";
    public static final String ROUTE_HOP_LANGUAGE = "route-hop";

    // Задача 1и: миграция
    public static final String MIGRATION_LANGUAGE = "migration-target";
    public static final String SERVICE_MIGRATION_TARGET = "migration-target";
}
