package com.ulticode.modules.contest.port;

import com.ulticode.app.api.service.ProblemFactsPort.ContestProblemFacts;

import java.util.Collection;
import java.util.Map;

/** App-local enrichment. Missing or unavailable problems are absent from the result. */
public interface ContestProblemFactsPort {
    Map<Long, ContestProblemFacts> findContestProblemFactsBatch(Collection<Long> problemIds);
}
