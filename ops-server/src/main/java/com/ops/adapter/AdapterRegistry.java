package com.ops.adapter;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AdapterRegistry {
    private final List<OpsAdapter> adapters;

    public List<AdapterHealth> healthAll() {
        return adapters.stream().map(OpsAdapter::health).toList();
    }
}
