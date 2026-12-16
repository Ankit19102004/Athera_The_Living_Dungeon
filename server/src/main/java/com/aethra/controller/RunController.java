package com.aethra.controller;

import com.aethra.dto.EndingResponse;
import com.aethra.dto.RestartResponse;
import com.aethra.service.RunService;
import com.aethra.service.RunQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints about the run of a hero: its ending and the restart. */
@RestController
@RequestMapping("/api/heroes/{id}")
public class RunController {
    private final RunQueryService queries;
    private final RunService runs;

    public RunController(RunQueryService queries, RunService runs) { this.queries = queries; this.runs = runs; }

    /** GET /api/heroes/{id}/ending: the ending, only once the run is finished (409 otherwise). */
    @GetMapping("/ending")
    public EndingResponse ending(@PathVariable Long id) { return queries.ending(id); }

    /** POST /api/heroes/{id}/restart: finish the run if still open and start a new hero. */
    @PostMapping("/restart")
    public RestartResponse restart(@PathVariable Long id) { return runs.restart(id); }
}
