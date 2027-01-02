package com.farmsight.gateway.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts each caller's requests. The minute starts with the caller's first request, and the count
 * is forgotten when it is over.
 *
 * <p>The counts are in memory, so a restart clears them and two copies of the gateway would each
 * keep their own.
 */
class RequestCounter {

  private final int limit;
  private final Cache<String, AtomicInteger> counts;

  RequestCounter(int limit, Ticker ticker) {
    this.limit = limit;
    this.counts =
        Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            // Keeps a flood from many addresses from filling the memory.
            .maximumSize(100_000)
            .ticker(ticker)
            .build();
  }

  boolean allows(String caller) {
    return counts.get(caller, first -> new AtomicInteger()).incrementAndGet() <= limit;
  }
}
