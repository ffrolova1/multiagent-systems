package ru.mas.common;

import jade.core.AID;
import jade.core.Agent;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAException;
import jade.domain.FIPAAgentManagement.ServiceDescription;

import java.util.ArrayList;
import java.util.List;

/**
 * Утилиты для работы с DF (Directory Facilitator, «жёлтые страницы» JADE).
 */
public final class DfUtils {

    private DfUtils() {
    }

    public static void register(Agent agent, String type, String name) throws FIPAException {
        DFAgentDescription description = new DFAgentDescription();
        description.setName(agent.getAID());

        ServiceDescription service = new ServiceDescription();
        service.setType(type);
        service.setName(name);
        description.addServices(service);

        DFService.register(agent, description);
    }

    public static void deregisterQuietly(Agent agent) {
        try {
            DFService.deregister(agent);
        } catch (FIPAException ignored) {
            // Агент уже дерегистрирован — это нормально при kill-switch.
        }
    }

    public static List<AID> search(Agent agent, String type) {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription service = new ServiceDescription();
        service.setType(type);
        template.addServices(service);

        List<AID> result = new ArrayList<>();
        try {
            DFAgentDescription[] found = DFService.search(agent, template);
            if (found != null) {
                for (DFAgentDescription description : found) {
                    result.add(description.getName());
                }
            }
        } catch (FIPAException e) {
            Log.error(agent.getLocalName(), "DF search failed: " + e.getMessage());
        }
        return result;
    }

    public static AID findOne(Agent agent, String type) {
        List<AID> found = search(agent, type);
        return found.isEmpty() ? null : found.get(0);
    }
}

