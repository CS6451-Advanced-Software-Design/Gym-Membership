package gym.membership.controller;

import gym.membership.port.in.RunDailyChecksUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the daily membership checks (UC13) every morning. Postman can also run them through
 * {@link MembershipController}.
 */
@Component
public class MembershipChecksJob {

    private final RunDailyChecksUseCase checks;

    public MembershipChecksJob(RunDailyChecksUseCase checks) {
        this.checks = checks;
    }

    @Scheduled(cron = "${gym.membership.checks-schedule}", zone = "${gym.membership.zone}")
    public void run() {
        checks.runDailyChecks();
    }
}
