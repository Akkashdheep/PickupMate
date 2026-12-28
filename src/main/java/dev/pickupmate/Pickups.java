package dev.pickupmate;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

interface Pickups extends JpaRepository<Pickup, Long>, JpaSpecificationExecutor<Pickup> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Pickup> findForUpdateById(long id);
}
