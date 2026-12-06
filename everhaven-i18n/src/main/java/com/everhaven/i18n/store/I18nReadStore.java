package com.everhaven.i18n.store;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * @author 史偕成
 * @date 2026/12/06 12:00
 **/
public interface I18nReadStore {

    Optional<I18nMessage> findMessage(String messageKey);

    List<I18nMessage> findEnabledMessages();

    List<I18nTranslation> findTranslations(
            Collection<String> messageKeys,
            Collection<String> localeCodes
    );
}
