package com.example.wallet;

import com.example.wallet.dto.TransferRequest;
import com.example.wallet.exception.IdempotencyConflictException;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.service.AccountService;
import com.example.wallet.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferServiceTest extends AbstractIntegrationTest {

    @Autowired AccountService accounts;
    @Autowired TransferService transfers;

    private String newAccount(long openingBalance) {
        String id = accounts.create("test").id();
        if (openingBalance > 0) accounts.deposit(id, openingBalance, null);
        return id;
    }

    private long balance(String id) {
        return accounts.get(id).balance();
    }

    // ---- the two tests the brief asks for ----

    @Test
    void transferThatWorks() {
        String a = newAccount(10_000);
        String b = newAccount(0);

        transfers.transfer(new TransferRequest(a, b, 2_500L), null);

        assertEquals(7_500, balance(a));
        assertEquals(2_500, balance(b));
    }

    @Test
    void transferThatIsRefused() {
        String a = newAccount(1_000);
        String b = newAccount(0);

        assertThrows(InsufficientFundsException.class,
                () -> transfers.transfer(new TransferRequest(a, b, 1_001L), null));

        assertEquals(1_000, balance(a));   // nothing moved
        assertEquals(0, balance(b));
    }

    // ---- stretches ----

    @Test
    void sameIdempotencyKeyAppliesOnce() {
        String a = newAccount(1_000);
        String b = newAccount(0);
        TransferRequest req = new TransferRequest(a, b, 400L);

        var first = transfers.transfer(req, "key-1-" + a);
        var second = transfers.transfer(req, "key-1-" + a);

        assertEquals(first, second);
        assertEquals(600, balance(a));
        assertEquals(400, balance(b));
    }

    @Test
    void idempotencyKeyReusedForDifferentRequestIsRejected() {
        String a = newAccount(1_000);
        String b = newAccount(0);
        String key = "key-2-" + a;
        transfers.transfer(new TransferRequest(a, b, 100L), key);

        assertThrows(IdempotencyConflictException.class,
                () -> transfers.transfer(new TransferRequest(a, b, 200L), key));
    }

    @Test
    void concurrentTransfersNeitherCreateNorDestroyMoney() throws Exception {
        int accountCount = 4;
        long opening = 10_000;
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < accountCount; i++) ids.add(newAccount(opening));

        int threads = 8, opsPerThread = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            final long seed = t;
            futures.add(pool.submit(() -> {
                Random rnd = new Random(seed);
                go.await();
                for (int i = 0; i < opsPerThread; i++) {
                    int x = rnd.nextInt(accountCount);
                    int y = (x + 1 + rnd.nextInt(accountCount - 1)) % accountCount;  // y != x, both directions occur
                    try {
                        transfers.transfer(new TransferRequest(ids.get(x), ids.get(y), 1L + rnd.nextInt(3_000)), null);
                    } catch (InsufficientFundsException ignored) {
                        // refused is fine; it just must never push a balance below zero
                    }
                }
                return null;
            }));
        }
        go.countDown();
        for (Future<?> f : futures) f.get();   // rethrows any unexpected exception (e.g. a deadlock)
        pool.shutdown();

        long total = 0;
        for (String id : ids) {
            long b = balance(id);
            assertTrue(b >= 0, "balance went negative");
            total += b;
        }
        assertEquals(accountCount * opening, total);
    }
}
