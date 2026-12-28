package dev.pickupmate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class DispatchTests {
    @Autowired Dispatch service;
    @Autowired Drivers drivers;

    @Test
    void distanceUsesKilometres() {
        assertThat(Dispatch.km(0, 0, 1, 0)).isCloseTo(111.195, within(0.001));
        assertThat(Dispatch.km(10, 78, 10, 78)).isZero();
    }

    @Test
    void selectsNearestAvailableAndKeepsAssignmentOnRetry() {
        var first = service.assign(101);
        assertThat(first.driver()).isEqualTo("Driver 02");
        assertThat(service.assign(101)).isEqualTo(first);
        assertThat(service.assign(103).driver()).isEqualTo("Driver 03");
        assertThat(drivers.findByAvailableTrueOrderById()).hasSize(1);
    }

    @Test
    void filtersCombine() {
        service.assign(101);
        assertThat(service.list("North", Pickup.Status.PENDING))
                .extracting(Dispatch.Summary::id).containsExactly(103L);
        assertThat(service.list(null, Pickup.Status.ASSIGNED)).hasSize(1);
    }

    @Test
    void outOfRangeLeavesRequestUnassigned() {
        assertThatThrownBy(() -> service.assign(104)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
        assertThat(service.list("East", Pickup.Status.PENDING)).hasSize(1);
    }
}
