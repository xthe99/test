package com.ops.adapter;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdapterHealth {
    private String name;
    private boolean up;
    private String detail;
}
