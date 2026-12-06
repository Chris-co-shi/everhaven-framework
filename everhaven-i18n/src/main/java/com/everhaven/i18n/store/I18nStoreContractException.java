package com.everhaven.i18n.store;

/**
 * 存储适配器返回值违反 I18nReadStore 或 I18nManagementStore 契约。
 * 与合法数据缺失及底层访问失败区分；不得作为回退条件。
 */
public final class I18nStoreContractException extends IllegalStateException {
    /**
     * 构造存储契约违规异常。
     *
     * @param message 违规原因，用于工程诊断
     */
    public I18nStoreContractException(String message) {
        super(message);
    }
}
