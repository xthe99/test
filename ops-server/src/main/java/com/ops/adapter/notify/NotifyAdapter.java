package com.ops.adapter.notify;

import com.ops.adapter.AdapterHealth;
import com.ops.adapter.OpsAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class NotifyAdapter implements OpsAdapter {
    private static final Logger log = LoggerFactory.getLogger(NotifyAdapter.class);
    private final List<Map<String, String>> outbox = new ArrayList<>();

    @Override
    public String name() {
        return "notify";
    }

    @Override
    public AdapterHealth health() {
        return new AdapterHealth(name(), true, "log-sink");
    }

    public synchronized void send(String channel, String title, String content) {
        Map<String, String> msg = Map.of("channel", channel, "title", title, "content", content);
        outbox.add(msg);
        log.info("[NOTIFY] {} | {} | {}", channel, title, content);
    }

    public synchronized List<Map<String, String>> recent() {
        return List.copyOf(outbox);
    }
}
