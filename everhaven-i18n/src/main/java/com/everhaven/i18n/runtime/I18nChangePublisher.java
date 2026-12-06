package com.everhaven.i18n.runtime;

/**
 * 宿主提供的变更通知交付能力，仅负责传递事件，不负责事务同步。
 * ManagementService 通过工作单元在实际提交后调用；宿主负责日志、补偿及跨实例传播。
 * 不保证进程崩溃时可靠投递。
 */
@FunctionalInterface
public interface I18nChangePublisher {
    void publish(I18nChangedEvent event);
}
