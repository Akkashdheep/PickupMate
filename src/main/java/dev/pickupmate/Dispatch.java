package dev.pickupmate;

import java.util.Comparator;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Dispatch {
    static final double RADIUS_KM = 5.0;
    private final Pickups pickups;
    private final Drivers drivers;
    private final ApplicationEventPublisher events;

    public Dispatch(Pickups pickups, Drivers drivers, ApplicationEventPublisher events) {
        this.pickups = pickups;
        this.drivers = drivers;
        this.events = events;
    }

    public record Summary(long id, String zone, String material, Pickup.Status status,
                          String driver, Double distanceKm) {
        static Summary of(Pickup p) {
            return new Summary(p.id, p.zone, p.material, p.status, p.driver, p.distanceKm);
        }
    }

    @Transactional(readOnly = true)
    public List<Summary> list(String zone, Pickup.Status status) {
        Specification<Pickup> filter = (root, query, cb) -> cb.conjunction();
        if (zone != null && !zone.isBlank()) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("zone"), zone));
        }
        if (status != null) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return pickups.findAll(filter, Sort.by("id")).stream().map(Summary::of).toList();
    }

    static double km(double lat1, double lon1, double lat2, double lon2) {
        double lat = Math.toRadians(lat2 - lat1);
        double lon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(lat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(lon / 2), 2);
        return 2 * 6371 * Math.asin(Math.sqrt(Math.clamp(a, 0.0, 1.0)));
    }

    private record Candidate(Driver driver, double distance) {}

    @Transactional
    public Summary assign(long id) {
        Pickup p = pickups.findForUpdateById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown request"));
        if (p.status == Pickup.Status.ASSIGNED) return Summary.of(p);

        // Lock available rows in a stable order. This is for a small local dataset.
        Candidate match = drivers.findByAvailableTrueOrderById().stream()
                .map(d -> new Candidate(d, km(p.latitude, p.longitude, d.latitude, d.longitude)))
                .filter(c -> c.distance <= RADIUS_KM)
                .min(Comparator.comparingDouble(Candidate::distance).thenComparingLong(c -> c.driver.id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No nearby driver"));

        match.driver.available = false;
        p.status = Pickup.Status.ASSIGNED;
        p.driver = match.driver.label;
        p.distanceKm = Math.round(match.distance * 100) / 100.0;
        Summary result = Summary.of(p);
        events.publishEvent(result);
        return result;
    }
}
