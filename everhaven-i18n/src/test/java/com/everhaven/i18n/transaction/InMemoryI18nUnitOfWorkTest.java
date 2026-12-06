package com.everhaven.i18n.transaction;

import com.everhaven.i18n.support.InMemoryI18nUnitOfWork;
import com.everhaven.i18n.model.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

class InMemoryI18nUnitOfWorkTest extends I18nUnitOfWorkContract {
    @Override
    protected I18nUnitOfWork newUnitOfWork() {
        return new InMemoryI18nUnitOfWork();
    }

    @Test
    void commitFailureDiscardsDataAndNotifications() {
        var raw = new InMemoryI18nUnitOfWork();
        var work = new ValidatedI18nUnitOfWork(raw);
        var failure = new IllegalStateException("commit failed");
        var count = new AtomicInteger();
        raw.failNextCommit(failure);
        assertThatThrownBy(() -> work.writeManagement(tx -> {
            var saved = tx.store().create(aggregate("wms.stock", "Stock"));
            tx.afterCommit(count::incrementAndGet);
            return saved;
        })).isSameAs(failure);
        assertThat(work.<List<Versioned<I18nMessage>>>readManagement(store -> store.findAllMessages())).isEmpty();
        assertThat(count.get()).isZero();
    }

    @Test
    void recordsNotificationFailureSeparatelyFromSuccessfulCommit() {
        var raw = new InMemoryI18nUnitOfWork();
        var work = new ValidatedI18nUnitOfWork(raw);
        var failure = new IllegalStateException("notification failed");
        work.writeManagement(tx -> {
            tx.store().create(aggregate("wms.stock", "Stock"));
            tx.afterCommit(() -> { throw failure; });
            return null;
        });
        assertThat(raw.notificationFailures()).containsExactly(failure);
        assertThat(work.<Optional<Versioned<I18nMessageAggregate>>>readManagement(store -> store.findAggregate("wms.stock"))).isPresent();
    }

    @Test
    void ownersHaveIndependentData() {
        var a = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork());
        var b = new ValidatedI18nUnitOfWork(new InMemoryI18nUnitOfWork());
        a.writeManagement(tx -> tx.store().create(aggregate("wms.stock", "A")));
        b.writeManagement(tx -> tx.store().create(aggregate("wms.stock", "B")));
        assertThat(a.readManagement(store -> store.findAggregate("wms.stock")).orElseThrow().value().translations())
                .extracting(com.everhaven.i18n.model.I18nTranslation::messageText).containsExactly("A");
        assertThat(b.readManagement(store -> store.findAggregate("wms.stock")).orElseThrow().value().translations())
                .extracting(com.everhaven.i18n.model.I18nTranslation::messageText).containsExactly("B");
    }
}
