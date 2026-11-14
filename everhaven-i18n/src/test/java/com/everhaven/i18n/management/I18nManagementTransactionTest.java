
package com.everhaven.i18n.management;

import com.everhaven.i18n.model.I18nMessage;
import com.everhaven.i18n.model.I18nTranslation;
import com.everhaven.i18n.runtime.I18nChangePublisher;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.runtime.LocalBaseLocalePolicy;
import com.everhaven.i18n.store.I18nStore;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(I18nManagementTransactionTest.TestConfig.class)
class I18nManagementTransactionTest {

    @Autowired
    private I18nManagementService service;

    @Autowired
    private I18nStore store;

    @Autowired
    private DataSource dataSource;

    @Test
    void saveTranslationMustRunInsideTransaction() {

        // 1. 准备测试数据
        I18nMessage message = new I18nMessage(
                "1001",
                "mdm.material.title",
                null,
                true,
                0L,
                Instant.EPOCH
        );

        I18nTranslation translation = new I18nTranslation(
                "2001",
                "1001",
                "en-US",
                "Hello {0}",
                0L,
                Instant.EPOCH
        );

        // 2. Service 必须经过 Spring 代理
        assertThat(AopUtils.isAopProxy(service)).isTrue();

        // 3. 调用前，测试线程不应存在活动事务
        assertThat(
                TransactionSynchronizationManager
                        .isActualTransactionActive()
        ).isFalse();

        // 4. 在 Store 被调用时检查事务状态
        when(store.message("1001", true))
                .thenAnswer(invocation -> {

                    boolean active =
                            TransactionSynchronizationManager
                                    .isActualTransactionActive();

                    assertThat(active).isTrue();

                    // 验证事务绑定了预期的 DataSource
                    assertThat(
                            TransactionSynchronizationManager
                                    .hasResource(dataSource)
                    ).isTrue();

                    return message;
                });

        // 5. 模拟当前没有任何译文
        when(store.translations("1001"))
                .thenReturn(List.of());

        // 6. 模拟创建译文成功
        when(store.createTranslation(
                "1001",
                "en-US",
                "Hello {0}"
        )).thenReturn(translation);

        // 7. 通过 Spring 代理调用业务方法
        I18nTranslation result = service.saveTranslation(
                "1001",
                "en-US",
                "Hello {0}",
                null
        );

        // 8. 验证执行结果
        assertThat(result).isSameAs(translation);

        verify(store).message("1001", true);
        verify(store).createTranslation(
                "1001",
                "en-US",
                "Hello {0}"
        );

        // 9. Service 返回后，事务应该已经结束
        assertThat(
                TransactionSynchronizationManager
                        .isActualTransactionActive()
        ).isFalse();

        assertThat(
                TransactionSynchronizationManager
                        .hasResource(dataSource)
        ).isFalse();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class TestConfig {

        @Bean(destroyMethod = "shutdown")
        EmbeddedDatabase dataSource() {
            return new EmbeddedDatabaseBuilder()
                    .generateUniqueName(true)
                    .setType(EmbeddedDatabaseType.H2)
                    .build();
        }

        @Bean
        DataSourceTransactionManager transactionManager(
                DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        I18nStore i18nStore() {
            return mock(I18nStore.class);
        }

        @Bean
        I18nLocalePolicy i18nLocalePolicy() {
            return new LocalBaseLocalePolicy("zh-CN");
        }

        @Bean
        I18nChangePublisher i18nChangePublisher() {
            // T1 只验证事务，不验证通知
            return locale -> {};
        }

        @Bean
        I18nManagementService i18nManagementService(
                I18nStore store,
                I18nLocalePolicy locales,
                I18nChangePublisher publisher) {

            return new I18nManagementService(
                    store,
                    locales,
                    publisher
            );
        }
    }
}
