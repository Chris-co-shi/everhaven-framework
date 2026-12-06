package com.everhaven.i18n.transaction;

/** 工作单元适配器违反可观察的回调、上下文或结果契约。 */
public final class I18nUnitOfWorkContractException extends IllegalStateException {
    public I18nUnitOfWorkContractException(String message) {
        super(message);
    }
}
