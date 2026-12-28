package dev.pickupmate;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/pickups")
public class DispatchApi {
    private final Dispatch dispatch;
    private final Set<SseEmitter> viewers = ConcurrentHashMap.newKeySet();

    public DispatchApi(Dispatch dispatch) {
        this.dispatch = dispatch;
    }

    @GetMapping
    public List<Dispatch.Summary> list(@RequestParam(required = false) String zone,
                                       @RequestParam(required = false) Pickup.Status status) {
        return dispatch.list(zone, status);
    }

    @PostMapping("/{id}/assign")
    public Dispatch.Summary assign(@PathVariable long id) {
        return dispatch.assign(id);
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter updates() throws IOException {
        var stream = new SseEmitter(120_000L);
        stream.onCompletion(() -> viewers.remove(stream));
        stream.onTimeout(() -> viewers.remove(stream));
        stream.onError(e -> viewers.remove(stream));
        stream.send(SseEmitter.event().name("ready").data("connected"));
        viewers.add(stream);
        return stream;
    }

    // Run only after the write commits. Clients reload with their own filters.
    @TransactionalEventListener
    public void notifyViewers(Dispatch.Summary change) {
        for (var stream : viewers) {
            try {
                stream.send(SseEmitter.event().name("assigned").data(change.id()));
            } catch (IOException | IllegalStateException disconnected) {
                viewers.remove(stream);
            }
        }
    }
}
