package com.aethra.service;

import com.aethra.dto.LeaderboardEntry;
import com.aethra.entity.Run;
import com.aethra.error.BadRequestException;
import com.aethra.error.NotFoundException;
import com.aethra.repository.RunRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The leaderboard of FINISHED runs (win or lose). Order: win endings first, then the highest floor,
 * then the shortest time, then the highest level. Equal runs share a rank (1, 2, 2, 4 ...).
 * The sorting itself is one database query (RunRepository.findLeaderboard).
 */
@Service
public class LeaderboardService {
    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;

    private final RunRepository runs;

    public LeaderboardService(RunRepository runs) { this.runs = runs; }

    @Transactional(readOnly = true)
    public List<LeaderboardEntry> top(int limit) {
        if (limit < 1 || limit > MAX_LIMIT)
            throw new BadRequestException("VALIDATION_ERROR", "limit must be between 1 and " + MAX_LIMIT);
        List<Run> best = runs.findLeaderboard(PageRequest.of(0, limit));
        List<LeaderboardEntry> out = new ArrayList<>();
        Run previous = null;
        int rank = 0;
        for (int i = 0; i < best.size(); i++) {
            Run r = best.get(i);
            if (previous == null || !sameRank(previous, r)) rank = i + 1;     // ties share the better rank
            out.add(entry(rank, r));
            previous = r;
        }
        return out;
    }

    /** This hero's own run and its rank among all finished runs. 404 if the hero has no finished run. */
    @Transactional(readOnly = true)
    public LeaderboardEntry mine(Long heroId) {
        Run run = runs.findByHeroId(heroId).filter(Run::isFinished)
                .orElseThrow(() -> new NotFoundException("NO_FINISHED_RUN", "This hero has no finished run yet."));
        long better = runs.countBetter(winRank(run), run.getFloorReached(), run.getDurationSeconds(), run.getLevel());
        return entry((int) better + 1, run);
    }

    private static boolean sameRank(Run a, Run b) {
        return winRank(a) == winRank(b) && a.getFloorReached() == b.getFloorReached()
                && a.getDurationSeconds().equals(b.getDurationSeconds()) && a.getLevel() == b.getLevel();
    }

    private static int winRank(Run r) { return r.isWon() ? 0 : 1; }

    private static LeaderboardEntry entry(int rank, Run r) {
        return new LeaderboardEntry(rank, r.getHeroName(), r.getHeroClass(), r.getLevel(), r.getFloorReached(),
                r.getEnding(), r.getTotalTurns(), r.getDurationSeconds());
    }
}
