package com.parkingflow.parkingflow.core.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import com.parkingflow.parkingflow.core.model.Ticket;
import com.parkingflow.parkingflow.core.model.TicketStatus;

import java.util.List;

public class TicketDao {
    private final EntityManager em;
    public TicketDao(EntityManager em) { this.em = em; }

    public Ticket find(Long id) { return em.find(Ticket.class, id); }

    public Ticket findForUpdate(Long id) { return em.find(Ticket.class, id, LockModeType.PESSIMISTIC_WRITE); }

    public List<Ticket> list(TicketStatus status, String spotCode, String plate) {
        StringBuilder jpql = new StringBuilder("select t from Ticket t where 1=1");
        if (status != null) jpql.append(" and t.status = :st");
        if (spotCode != null) jpql.append(" and t.spot.code = :sc");
        if (plate != null) jpql.append(" and t.vehicle.licensePlate = :pl");
        jpql.append(" order by t.id");
        TypedQuery<Ticket> q = em.createQuery(jpql.toString(), Ticket.class);
        if (status != null) q.setParameter("st", status);
        if (spotCode != null) q.setParameter("sc", spotCode);
        if (plate != null) q.setParameter("pl", plate);
        return q.getResultList();
    }

    public boolean hasOpenTicketForVehicle(Long vehicleId) {
        Long n = em.createQuery("select count(t) from Ticket t where t.vehicle.id = :v and t.status = :s", Long.class)
                .setParameter("v", vehicleId).setParameter("s", TicketStatus.OPEN).getSingleResult();
        return n > 0;
    }

    public void persist(Ticket t) { em.persist(t); }
    public void remove(Ticket t) { em.remove(t); }
}
