package com.parkingflow.parkingflow.core.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import com.parkingflow.parkingflow.core.model.Spot;
import com.parkingflow.parkingflow.core.model.SpotStatus;
import com.parkingflow.parkingflow.core.model.SpotType;

import java.util.List;

public class SpotDao {
    private final EntityManager em;
    public SpotDao(EntityManager em) { this.em = em; }

    public Spot find(Long id) { return em.find(Spot.class, id); }

    /** @param lock true = SELECT ... FOR UPDATE (used by the SOAP business rules) */
    public Spot findByCode(String code, boolean lock) {
        TypedQuery<Spot> q = em.createQuery("select s from Spot s where s.code = :c", Spot.class)
                .setParameter("c", code);
        if (lock) q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        List<Spot> r = q.getResultList();
        return r.isEmpty() ? null : r.get(0);
    }

    public List<Spot> list(SpotStatus status, SpotType type) {
        StringBuilder jpql = new StringBuilder("select s from Spot s where 1=1");
        if (status != null) jpql.append(" and s.status = :st");
        if (type != null) jpql.append(" and s.type = :tp");
        jpql.append(" order by s.code");
        TypedQuery<Spot> q = em.createQuery(jpql.toString(), Spot.class);
        if (status != null) q.setParameter("st", status);
        if (type != null) q.setParameter("tp", type);
        return q.getResultList();
    }

    public void persist(Spot s) { em.persist(s); }
    public void remove(Spot s) { em.remove(s); }

    public boolean hasTickets(Long spotId) {
        Long n = em.createQuery("select count(t) from Ticket t where t.spot.id = :id", Long.class)
                .setParameter("id", spotId).getSingleResult();
        return n > 0;
    }
}
