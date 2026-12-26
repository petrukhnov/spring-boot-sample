package com.petrukhnov.interview

import com.petrukhnov.interview.notification.ImpactOutboxProcessor
import com.petrukhnov.interview.notification.ImpactOutboxWakeUpEvent
import com.petrukhnov.interview.notification.ImpactOutboxWakeUpListener
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.sql.DataSource
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate

@SpringJUnitConfig(ImpactOutboxWakeUpTests.Config::class)
class ImpactOutboxWakeUpTests {
    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Autowired
    private lateinit var eventPublisher: ApplicationEventPublisher

    @Autowired
    private lateinit var impactOutboxProcessor: ImpactOutboxProcessor

    @Test
    fun `wake-up runs asynchronously after transaction commit`() {
        val eventId = UUID.randomUUID()
        val requestThread = Thread.currentThread()
        val committed = AtomicBoolean(false)
        val workerState = AtomicReference<Pair<Thread, Boolean>?>(null)
        val completed = CountDownLatch(1)

        Mockito.doAnswer {
            workerState.set(Thread.currentThread() to committed.get())
            completed.countDown()
            true
        }.`when`(impactOutboxProcessor).processEvent(eventId)

        TransactionTemplate(transactionManager).executeWithoutResult {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        committed.set(true)
                    }
                },
            )
            eventPublisher.publishEvent(ImpactOutboxWakeUpEvent(eventId))
            Mockito.verify(impactOutboxProcessor, Mockito.never()).processEvent(eventId)
        }

        assertTrue(completed.await(2, TimeUnit.SECONDS))
        assertTrue(workerState.get()?.second == true)
        assertNotSame(requestThread, workerState.get()?.first)
    }

    @Test
    fun `rollback discards wake-up signal`() {
        val eventId = UUID.randomUUID()

        assertThrows(IllegalStateException::class.java) {
            TransactionTemplate(transactionManager).executeWithoutResult {
                eventPublisher.publishEvent(ImpactOutboxWakeUpEvent(eventId))
                throw IllegalStateException("rollback")
            }
        }

        Mockito.verify(impactOutboxProcessor, Mockito.never()).processEvent(eventId)
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAsync
    @EnableTransactionManagement
    @Import(ImpactOutboxWakeUpListener::class)
    class Config {
        @Bean
        fun dataSource(): DataSource = DriverManagerDataSource(
            "jdbc:h2:mem:impact-outbox-wakeup;DB_CLOSE_DELAY=-1",
            "sa",
            "",
        )

        @Bean
        fun transactionManager(dataSource: DataSource): PlatformTransactionManager =
            DataSourceTransactionManager(dataSource)

        @Bean
        fun impactOutboxProcessor(): ImpactOutboxProcessor = Mockito.mock(ImpactOutboxProcessor::class.java)
    }
}