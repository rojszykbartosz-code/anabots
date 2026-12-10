package pl.anaboty.bot;

import pl.anaboty.AnabotyClient;

/**
 * Podążanie za celem + formacje:
 *  0 = brak (prosto do celu)
 *  1 = szereg (bok w bok)
 *  2 = kolejka (jeden za drugim)
 *  3 = koło wokół lidera
 */
class Follow {

    private static final double STOP_DISTANCE = 2.2;

    private int jumpHold;
    private int stuckTicks;
    private int randomJumpTimer = 40;

    /**
     * @param formationSlot  0 = lider / środek; 1,2,3... = kolejne pozycje
     * @param leaderYaw      yaw lidera (stopnie)
     */
    void tick(Body b, World w, double targetX, double targetY, double targetZ,
              int formationSlot, float leaderYaw) {

        double spacing = AnabotyClient.formationSpacing;
        int mode = AnabotyClient.formationMode;

        double goalX = targetX;
        double goalZ = targetZ;

        if (mode != 0 && formationSlot != 0) {
            double rad;
            switch (mode) {
                case 1: // SZEREG (bok w bok, prostopadle do yaw lidera)
                    rad = Math.toRadians(leaderYaw + 90.0);
                    double offset = formationSlot * spacing;
                    // naprzemiennie lewo/prawo: nieparzyste lewo, parzyste prawo
                    int side = ((formationSlot + 1) / 2);
                    double sign = (formationSlot % 2 == 1) ? 1.0 : -1.0;
                    goalX = targetX - Math.sin(rad) * (side * spacing * sign);
                    goalZ = targetZ + Math.cos(rad) * (side * spacing * sign);
                    break;

                case 2: // KOLEJKA (za liderem)
                    rad = Math.toRadians(leaderYaw);
                    // za liderem = przeciwny kierunek patrzenia
                    goalX = targetX + Math.sin(rad) * (formationSlot * spacing);
                    goalZ = targetZ - Math.cos(rad) * (formationSlot * spacing);
                    break;

                case 3: // KOŁO
                    double angle = Math.toRadians(leaderYaw) + (formationSlot * (2 * Math.PI / Math.max(6, formationSlot + 2)));
                    goalX = targetX + Math.sin(angle) * (spacing * 1.5);
                    goalZ = targetZ + Math.cos(angle) * (spacing * 1.5);
                    break;

                default:
                    break;
            }
        }

        double dx = goalX - b.x;
        double dz = goalZ - b.z;
        double dist = Math.hypot(dx, dz);

        if (dist <= STOP_DISTANCE) {
            Wander.release(b);
            this.stuckTicks = 0;
            this.maybeIdleJump(b);
            // patrz w stronę lidera / celu
            if (dist > 0.1) {
                b.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            }
            return;
        }

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        b.yaw = yaw;
        b.forward = 1.0f;
        b.sideways = 0.0f;
        b.sprinting = dist > 6.0;

        if (b.horizontalCollision && b.onGround) {
            if (++this.stuckTicks > 3) {
                this.jumpHold = 4;
                this.stuckTicks = 0;
            }
        } else {
            this.stuckTicks = 0;
        }

        if (b.inWater()) {
            b.jumping = true;
        } else if (this.jumpHold > 0) {
            --this.jumpHold;
            b.jumping = true;
        } else {
            b.jumping = false;
        }
    }

    void idleJumpOnly(Body b) {
        Wander.release(b);
        this.maybeIdleJump(b);
    }

    private void maybeIdleJump(Body b) {
        if (--this.randomJumpTimer <= 0) {
            if (b.onGround) {
                b.jumping = true;
            }
            this.randomJumpTimer = 15 + (int) (Math.random() * 20);
        } else {
            b.jumping = false;
        }
    }

    void reset() {
        this.jumpHold = 0;
        this.stuckTicks = 0;
        this.randomJumpTimer = 40;
    }
}
