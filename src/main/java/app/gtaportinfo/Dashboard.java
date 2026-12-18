package app.gtaportinfo;

import org.springframework.web.bind.annotation.*;
import java.util.*;
import static app.gtaportinfo.Lab.*;

@RestController
@RequestMapping("/api")
class Dashboard {
    private final Store store;
    private final Collector collector;

    Dashboard(Store store, Collector collector) {
        this.store = store;
        this.collector = collector;
    }

    record View(Snapshot lab, Map<String,Version> versions, Map<String,List<Point>> history,
                long samplesAt, Collector.State state) {}

    @GetMapping("/dashboard")
    View dashboard() {
        return new View(store.latest(), store.versions(), store.history(), store.hardwareTime(), collector.state());
    }

    @GetMapping(value="/samples", produces="application/json")
    String samples() { return store.samples(); }

    @PostMapping(value="/refresh", headers="X-GTAPortInfo=refresh")
    Map<String,Boolean> refresh() { return Map.of("started", collector.start()); }
}
