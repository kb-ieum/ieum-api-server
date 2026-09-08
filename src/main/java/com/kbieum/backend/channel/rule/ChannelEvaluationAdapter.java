package com.kbieum.backend.channel.rule;

import com.kbieum.backend.channel.master.ChannelEvaluationRepository;
import com.kbieum.backend.channel.master.ChannelTask.FieldType;
import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ChannelEvaluationAdapter implements ChannelEvaluationPort {

    private static final double SIGNUP_DAYS_SCORE = 8;
    private static final double COMPLETED_TASKS_SCORE = 12;
    private static final double RECENT_FREQUENCY_SCORE = 10;

    private final ChannelEvaluationRepository repository;
    private final ChannelRuleEvaluator ruleEvaluator;
    private final ChannelScoreEvaluator scoreEvaluator;
    private final Clock clock;
    private final double noHistorySuccessScore;
    private final double guardianScore;

    public ChannelEvaluationAdapter(
            ChannelEvaluationRepository repository,
            ChannelScoreEvaluator scoreEvaluator,
            Clock clock,
            @Value("${app.channel.no-history-success-score}") double noHistorySuccessScore,
            @Value("${app.channel.guardian-score}") double guardianScore
    ) {
        this.repository = repository;
        this.ruleEvaluator = new ChannelRuleEvaluator(fieldWeights());
        this.scoreEvaluator = scoreEvaluator;
        this.clock = clock;
        this.noHistorySuccessScore = noHistorySuccessScore;
        this.guardianScore = guardianScore;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Evaluation> evaluate(Request request) {
        var context = repository.findContext(request.taskInstanceId());
        var plan = ruleEvaluator.evaluate(repository.findTask(context));
        double staticProfileScore = staticProfileScore(
                repository.findProfile(context.userId(), context.taskTypeId()));
        return scoreEvaluator.evaluate(plan, context.currentStepId(), staticProfileScore,
                        new ChannelScoreEvaluator.Signals(
                                request.retryCount(), request.confusionCount(), request.helpCount()),
                        request.continueRemotely())
                .map(result -> new Evaluation(result.score(), result.suggestInPerson(), context.taskName()));
    }

    private double staticProfileScore(ChannelEvaluationRepository.Profile profile) {
        double success = profile.successRate() == null
                ? noHistorySuccessScore : profile.successRate() * 30;
        var base = profile.base();
        if (base == null) {
            return success + guardianScore;
        }
        long signupDays = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(
                base.signupDate(), LocalDate.now(clock)));
        double experience = Math.min(signupDays / 30.0, 1) * SIGNUP_DAYS_SCORE
                + Math.min(base.totalCompletedTasks() / 20.0, 1) * COMPLETED_TASKS_SCORE
                + Math.min(base.recent30dFrequency() / 10.0, 1) * RECENT_FREQUENCY_SCORE;
        return success + experience + guardianScore;
    }

    private static EnumMap<FieldType, Integer> fieldWeights() {
        var weights = new EnumMap<FieldType, Integer>(FieldType.class);
        for (FieldType type : FieldType.values()) {
            weights.put(type, 1);
        }
        weights.put(FieldType.PLACE, 2);
        weights.put(FieldType.CHOICE, 3);
        return weights;
    }
}
