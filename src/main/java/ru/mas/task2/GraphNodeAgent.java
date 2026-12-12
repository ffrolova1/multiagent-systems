package ru.mas.task2;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.leap.Iterator;
import ru.mas.common.Cli;
import ru.mas.common.Log;
import ru.mas.common.Messages;
import ru.mas.common.Protocol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Задача 2а/2в: узел неориентированного графа.
 *
 * <p>Агент знает только своих соседей (имена передаются аргументами). Поиск
 * маршрута выполняется распределённым затоплением (flooding): запрос уходит
 * соседям, в сообщении переносится путь и уникальный идентификатор поиска.
 * Проверка пути и множества уже обработанных поисков защищает от зацикливания,
 * поэтому алгоритм работает и в циклическом графе (задача 2в).</p>
 *
 * <p>Клиент отправляет REQUEST с языком {@code route} и именем целевого узла.
 * Входной узел отвечает CONFIRM со списком имён через перевод строки либо
 * DISCONFIRM, если маршрут не найден за отведённое время.</p>
 *
 * <p>Аргументы: имена соседей (позиционно) или
 * {@code -neighbours=a2,a3}.</p>
 */
public class GraphNodeAgent extends Agent {

    private final List<AID> neighbours = new ArrayList<>();
    private final Map<String, Search> searches = new HashMap<>();
    private final Map<String, Long> seenSearches = new HashMap<>();

    private long searchTimeoutMs = 4_000;

    @Override
    protected void setup() {
        Cli cli = Cli.of(getArguments());
        searchTimeoutMs = cli.getLong("searchTimeoutMs", 4_000);

        List<String> names = new ArrayList<>(cli.getList("neighbours", ""));
        names.addAll(cli.positional());
        for (String name : new LinkedHashSet<>(names)) {
            if (!name.equals(getLocalName())) {
                neighbours.add(new AID(name, AID.ISLOCALNAME));
            }
        }

        Log.info(getLocalName(), "Узел графа готов. Соседи: " + neighbourNames());

        addBehaviour(new RouteBehaviour());
        addBehaviour(new TickerBehaviour(this, 250) {
            @Override
            protected void onTick() {
                expireSearches();
                expireSeenSearches();
            }
        });
    }

    private String neighbourNames() {
        StringBuilder builder = new StringBuilder();
        for (AID neighbour : neighbours) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(neighbour.getLocalName());
        }
        return builder.length() == 0 ? "<нет>" : builder.toString();
    }

    private void startSearch(String target, AID client, String clientConversationId) {
        String searchId = UUID.randomUUID().toString();
        searches.put(searchId, new Search(client, clientConversationId, target,
                System.currentTimeMillis() + searchTimeoutMs));
        seenSearches.put(searchId, System.currentTimeMillis());

        Log.info(getLocalName(), "Начинаю поиск маршрута до '" + target
                + "' для " + client.getLocalName() + ", searchId=" + shortId(searchId));

        sendHops(target, searchId, getLocalName(), getAID());
    }

    private void sendHops(String target, String searchId, String path, AID origin) {
        for (AID neighbour : neighbours) {
            if (pathContains(path, neighbour.getLocalName())) {
                continue;
            }
            ACLMessage hop = new ACLMessage(ACLMessage.REQUEST);
            hop.setLanguage(Protocol.ROUTE_HOP_LANGUAGE);
            hop.setConversationId(searchId);
            hop.setContent(target + ";" + searchId + ";" + path);
            hop.addReplyTo(origin);
            hop.addReceiver(neighbour);
            send(hop);
        }
    }

    private void handleHop(ACLMessage message) {
        String[] parts = Messages.text(message).split(";", 3);
        if (parts.length != 3) {
            Log.warn(getLocalName(), "Некорректный route-hop: " + Messages.text(message));
            return;
        }

        String target = parts[0].trim();
        String searchId = parts[1].trim();
        String path = parts[2].trim();

        if (pathContains(path, getLocalName())) {
            return;
        }

        if (target.equals(getLocalName())) {
            String fullPath = path + "," + getLocalName();
            AID origin = firstReplyTo(message);
            ACLMessage found = new ACLMessage(ACLMessage.CONFIRM);
            found.setLanguage(Protocol.ROUTE_LANGUAGE);
            found.setConversationId(searchId);
            found.setContent(fullPath);
            found.addReceiver(origin);
            send(found);
            Log.info(getLocalName(), "Цель найдена, маршрут: " + fullPath
                    + " -> " + origin.getLocalName());
            return;
        }

        if (seenSearches.containsKey(searchId)) {
            return;
        }
        seenSearches.put(searchId, System.currentTimeMillis());

        Log.info(getLocalName(), "Пересылаю поиск '" + target + "' дальше, путь: "
                + path + " -> " + getLocalName());
        sendHops(target, searchId, path + "," + getLocalName(), firstReplyTo(message));
    }

    private void handleSearchReply(ACLMessage message) {
        Search search = searches.remove(message.getConversationId());
        if (search == null) {
            return;
        }

        if (message.getPerformative() == ACLMessage.CONFIRM) {
            String route = Messages.text(message).replace(",", "\n");
            ACLMessage reply = new ACLMessage(ACLMessage.CONFIRM);
            reply.addReceiver(search.client);
            reply.setLanguage(Protocol.ROUTE_LANGUAGE);
            reply.setConversationId(search.clientConversationId);
            reply.setContent(route);
            send(reply);
            Log.info(getLocalName(), "Отправляю маршрут клиенту "
                    + search.client.getLocalName() + ":\n" + route);
        } else {
            sendNoRoute(search, message.getContent());
        }
    }

    private void sendNoRoute(Search search, String reason) {
        ACLMessage reply = new ACLMessage(ACLMessage.DISCONFIRM);
        reply.addReceiver(search.client);
        reply.setLanguage(Protocol.ROUTE_LANGUAGE);
        reply.setConversationId(search.clientConversationId);
        reply.setContent(reason == null ? "Маршрут не найден" : reason);
        send(reply);
        Log.warn(getLocalName(), "DISCONFIRM -> " + search.client.getLocalName()
                + ": " + reply.getContent());
    }

    private void expireSearches() {
        long now = System.currentTimeMillis();
        List<String> expired = new ArrayList<>();
        for (Map.Entry<String, Search> entry : searches.entrySet()) {
            if (now > entry.getValue().deadline) {
                expired.add(entry.getKey());
            }
        }
        for (String searchId : expired) {
            Search search = searches.remove(searchId);
            Log.warn(getLocalName(), "Таймаут поиска '" + search.target + "' ("
                    + shortId(searchId) + ")");
            sendNoRoute(search, "Узел '" + search.target + "' не найден");
        }
    }

    private void expireSeenSearches() {
        long now = System.currentTimeMillis();
        seenSearches.entrySet().removeIf(entry -> now - entry.getValue() > 30_000);
    }

    private static boolean pathContains(String path, String name) {
        for (String part : path.split(",")) {
            if (part.trim().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static AID firstReplyTo(ACLMessage message) {
        Iterator iterator = message.getAllReplyTo();
        if (iterator != null && iterator.hasNext()) {
            return (AID) iterator.next();
        }
        return message.getSender();
    }

    private static String shortId(String id) {
        return id.length() <= 8 ? id : id.substring(0, 8);
    }

    @Override
    protected void takeDown() {
        Log.info(getLocalName(), "Узел графа завершил работу.");
    }

    private static final class Search {
        private final AID client;
        private final String clientConversationId;
        private final String target;
        private final long deadline;

        private Search(AID client, String clientConversationId, String target, long deadline) {
            this.client = client;
            this.clientConversationId = clientConversationId;
            this.target = target;
            this.deadline = deadline;
        }
    }

    /**
     * Обработка клиентских запросов, hop-сообщений и ответов о найденном пути.
     */
    private class RouteBehaviour extends CyclicBehaviour {
        private final MessageTemplate template = MessageTemplate.or(
                MessageTemplate.MatchLanguage(Protocol.ROUTE_LANGUAGE),
                MessageTemplate.MatchLanguage(Protocol.ROUTE_HOP_LANGUAGE));

        @Override
        public void action() {
            ACLMessage message = receive(template);
            if (message == null) {
                block(100);
                return;
            }

            if (Protocol.ROUTE_HOP_LANGUAGE.equals(message.getLanguage())) {
                handleHop(message);
                return;
            }

            // Язык route: либо запрос клиента, либо CONFIRM от целевого узла.
            if (message.getPerformative() == ACLMessage.CONFIRM
                    || message.getPerformative() == ACLMessage.DISCONFIRM) {
                handleSearchReply(message);
                return;
            }

            if (message.getPerformative() == ACLMessage.REQUEST) {
                String target = Messages.text(message);
                if (target.isEmpty()) {
                    ACLMessage reply = message.createReply();
                    reply.setPerformative(ACLMessage.FAILURE);
                    reply.setLanguage(Protocol.ROUTE_LANGUAGE);
                    reply.setContent("Пустое имя целевого узла");
                    send(reply);
                    return;
                }

                if (target.equals(getLocalName())) {
                    ACLMessage reply = message.createReply();
                    reply.setPerformative(ACLMessage.CONFIRM);
                    reply.setLanguage(Protocol.ROUTE_LANGUAGE);
                    reply.setContent(getLocalName());
                    send(reply);
                    Log.info(getLocalName(), "Клиент уже в целевом узле");
                    return;
                }

                startSearch(target, message.getSender(), message.getConversationId());
            }
        }
    }
}
