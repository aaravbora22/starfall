import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Testable boss attack and summon timing, independent of Swing and rendering.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public final class BossAttackController {

    public static final long PHASE_ONE_INTERVAL_MILLIS = 1500;
    public static final long PHASE_TWO_INTERVAL_MILLIS = 1000;
    public static final long PHASE_THREE_INTERVAL_MILLIS = 750;
    public static final long SUMMON_INTERVAL_MILLIS = 5000;
    public static final int MAX_SUMMONED_ENEMIES = 2;

    private static final double[] SPREAD_ANGLES_DEGREES = {-24, -12, 0, 12, 24};

    public interface Clock {
        long millis();
    }

    public static final class Update {
        private final List<EnemyBullet> bullets;
        private final boolean summonChaser;

        private Update(List<EnemyBullet> bullets, boolean summonChaser) {
            this.bullets = Collections.unmodifiableList(bullets);
            this.summonChaser = summonChaser;
        }

        public List<EnemyBullet> getBullets() {
            return bullets;
        }

        public boolean shouldSummonChaser() {
            return summonChaser;
        }
    }

    private final Clock clock;
    private Boss.Phase currentPhase;
    private long lastAttackMillis;
    private long lastSummonMillis;

    public BossAttackController() {
        this(System::currentTimeMillis);
    }

    public BossAttackController(Clock clock) {
        this.clock = clock;
    }

    /**
     * Advances cooldowns and returns any bullets or summon request due now.
     * A phase change starts fresh cooldowns for that phase.
     */
    public Update update(Boss boss, double targetX, double targetY,
            int activeSummonedEnemies) {
        long now = clock.millis();
        Boss.Phase phase = boss.getPhase();
        if (phase != currentPhase) {
            currentPhase = phase;
            lastAttackMillis = now;
            if (phase == Boss.Phase.PHASE_3) {
                lastSummonMillis = now;
            }
        }

        List<EnemyBullet> bullets = new ArrayList<>();
        long interval = attackInterval(phase);
        if (now - lastAttackMillis >= interval) {
            lastAttackMillis = now;
            fireAttack(boss, targetX, targetY, phase, bullets);
        }

        boolean summon = false;
        if (phase == Boss.Phase.PHASE_3
                && now - lastSummonMillis >= SUMMON_INTERVAL_MILLIS
                && activeSummonedEnemies < MAX_SUMMONED_ENEMIES) {
            lastSummonMillis = now;
            summon = true;
        }
        return new Update(bullets, summon);
    }

    private long attackInterval(Boss.Phase phase) {
        if (phase == Boss.Phase.PHASE_1) {
            return PHASE_ONE_INTERVAL_MILLIS;
        }
        if (phase == Boss.Phase.PHASE_2) {
            return PHASE_TWO_INTERVAL_MILLIS;
        }
        if (phase == Boss.Phase.PHASE_3) {
            return PHASE_THREE_INTERVAL_MILLIS;
        }
        throw new IllegalStateException("Unknown boss phase: " + phase);
    }

    private void fireAttack(Boss boss, double targetX, double targetY,
            Boss.Phase phase, List<EnemyBullet> bullets) {
        double muzzleCenterX = boss.getX() + Boss.getBossWidth() / 2.0;
        double muzzleCenterY = boss.getY() + Boss.getBossHeight();
        double startX = muzzleCenterX - EnemyBullet.getWidth() / 2.0;
        double startY = muzzleCenterY;
        double directionX = targetX - muzzleCenterX;
        double directionY = targetY - muzzleCenterY;

        if (phase == Boss.Phase.PHASE_1) {
            bullets.add(new EnemyBullet(startX, startY, directionX, directionY));
            return;
        }

        for (double angle : SPREAD_ANGLES_DEGREES) {
            double radians = Math.toRadians(angle);
            double spreadX = directionX * Math.cos(radians)
                    - directionY * Math.sin(radians);
            double spreadY = directionX * Math.sin(radians)
                    + directionY * Math.cos(radians);
            bullets.add(new EnemyBullet(startX, startY, spreadX, spreadY));
        }
    }
}
