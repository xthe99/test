package com.ops.cmdb.model;

public enum BindingType {
    NACOS_CONFIG,
    NACOS_NAMING,
    K8S_DEPLOYMENT,
    ARGO_APP,
    PROM_JOB,
    GRAFANA_UID,
    BYTEBASE_DB,
    ALERT_RULE_GROUP
}
