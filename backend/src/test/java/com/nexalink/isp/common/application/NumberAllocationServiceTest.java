package com.nexalink.isp.common.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class NumberAllocationServiceTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private NumberAllocationService numberAllocationService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void resetSequence() {
        jdbcTemplate.update("DELETE FROM number_sequence WHERE sequence_key = 'test'");
        jdbcTemplate.update("INSERT INTO number_sequence "
                        + "(sequence_key, prefix, padding, next_value, reset_policy, version) "
                        + "VALUES ('test', 'TST-', 6, 1, 'NONE', 0)");
    }

    @Test
    void allocationUsesPrefixAndZeroPadding() {
        assertThat(numberAllocationService.allocate("test")).isEqualTo("TST-000001");
        assertThat(numberAllocationService.allocate("test")).isEqualTo("TST-000002");
    }

    @Test
    void rollbackDoesNotConsumeANumber() {
        new TransactionTemplate(transactionManager).execute(status -> {
            assertThat(numberAllocationService.allocate("test")).isEqualTo("TST-000001");
            status.setRollbackOnly();
            return null;
        });

        assertThat(numberAllocationService.allocate("test")).isEqualTo("TST-000001");
    }

    @Test
    void concurrentAllocationsAreUniqueAndGapless() throws Exception {
        int allocationCount = 40;
        try (var executor = Executors.newFixedThreadPool(8)) {
            List<java.util.concurrent.Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < allocationCount; i++) {
                futures.add(executor.submit(() -> numberAllocationService.allocate("test")));
            }
            List<String> numbers = new ArrayList<>();
            for (var future : futures) {
                numbers.add(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(numbers).doesNotHaveDuplicates();
            assertThat(numbers).containsExactlyInAnyOrderElementsOf(LongStream.rangeClosed(1, allocationCount)
                    .mapToObj(value -> "TST-%06d".formatted(value)).toList());
        }
    }
}
