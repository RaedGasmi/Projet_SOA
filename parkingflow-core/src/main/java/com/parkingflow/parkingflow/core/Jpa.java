package com.parkingflow.parkingflow.core;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Single access point to JPA. The EntityManagerFactory is created lazily.
 * Connection settings can be overridden with environment variables
 * DB_URL, DB_USER, DB_PASSWORD or with system properties db.url, db.user, db.password.
 */
public final class Jpa {

    private static volatile EntityManagerFactory emf;

    private Jpa() { }

    private static String setting(String prop, String env) {
        String v = System.getProperty(prop);
        return (v != null && !v.isBlank()) ? v : System.getenv(env);
    }

    private static EntityManagerFactory factory() {
        if (emf == null) {
            synchronized (Jpa.class) {
                if (emf == null) {
                    Map<String, Object> overrides = new HashMap<>();
                    String url = setting("db.url", "DB_URL");
                    String user = setting("db.user", "DB_USER");
                    String pwd = setting("db.password", "DB_PASSWORD");
                    if (url != null) overrides.put("jakarta.persistence.jdbc.url", url);
                    if (user != null) overrides.put("jakarta.persistence.jdbc.user", user);
                    if (pwd != null) overrides.put("jakarta.persistence.jdbc.password", pwd);
                    emf = Persistence.createEntityManagerFactory("parkingflowPU", overrides);
                }
            }
        }
        return emf;
    }

    /** Runs work inside a transaction (commit on success, rollback on any exception). */
    public static <R> R tx(Function<EntityManager, R> work) {
        EntityManager em = factory().createEntityManager();
        EntityTransaction t = em.getTransaction();
        try {
            t.begin();
            R result = work.apply(em);
            t.commit();
            return result;
        } catch (RuntimeException e) {
            if (t.isActive()) t.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Runs read-only work (no transaction). */
    public static <R> R read(Function<EntityManager, R> work) {
        EntityManager em = factory().createEntityManager();
        try {
            return work.apply(em);
        } finally {
            em.close();
        }
    }

    public static void close() {
        if (emf != null) { emf.close(); emf = null; }
    }
}
