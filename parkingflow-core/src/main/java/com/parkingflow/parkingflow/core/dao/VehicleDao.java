package com.parkingflow.parkingflow.core.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import com.parkingflow.parkingflow.core.model.Vehicle;
import com.parkingflow.parkingflow.core.model.VehicleType;

import java.util.List;

public class VehicleDao {
    private final EntityManager em;
    public VehicleDao(EntityManager em) { this.em = em; }

    public Vehicle find(Long id) { return em.find(Vehicle.class, id); }

    public Vehicle findByPlate(String plate) {
        List<Vehicle> r = em.createQuery("select v from Vehicle v where v.licensePlate = :p", Vehicle.class)
                .setParameter("p", plate).getResultList();
        return r.isEmpty() ? null : r.get(0);
    }

    public List<Vehicle> list(VehicleType type, Boolean subscribed) {
        StringBuilder jpql = new StringBuilder("select v from Vehicle v where 1=1");
        if (type != null) jpql.append(" and v.vehicleType = :tp");
        if (subscribed != null) jpql.append(" and v.hasSubscription = :sub");
        jpql.append(" order by v.licensePlate");
        TypedQuery<Vehicle> q = em.createQuery(jpql.toString(), Vehicle.class);
        if (type != null) q.setParameter("tp", type);
        if (subscribed != null) q.setParameter("sub", subscribed);
        return q.getResultList();
    }

    public void persist(Vehicle v) { em.persist(v); }
    public void remove(Vehicle v) { em.remove(v); }

    public boolean hasTickets(Long vehicleId) {
        Long n = em.createQuery("select count(t) from Ticket t where t.vehicle.id = :id", Long.class)
                .setParameter("id", vehicleId).getSingleResult();
        return n > 0;
    }
}
