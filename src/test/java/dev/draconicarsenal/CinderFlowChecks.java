package dev.draconicarsenal;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

import static dev.draconicarsenal.CinderFlow.*;

public final class CinderFlowChecks {
    private static void require(boolean ok, String rule) {
        if (!ok) throw new AssertionError(rule);
    }

    private static void requireFrame(BufferedImage image, int x, int y, int w, int h) {
        for (int v = y; v < y + h; v++) {
            for (int u = x; u < x + w; u++) {
                if ((image.getRGB(u, v) >>> 24) != 0) return;
            }
        }
        throw new AssertionError("Empty heartlock frame at " + x + ", " + y);
    }

    private static void checkHeartlock() throws IOException {
        try (var input = CinderFlowChecks.class.getResourceAsStream(
                "/assets/draconic_arsenal/textures/gui/cinder_heartlock.png")) {
            require(input != null, "Missing heartlock texture");
            var atlas = ImageIO.read(input);
            require(atlas.getWidth() == 1024 && atlas.getHeight() == 1024, "Heartlock atlas dimensions");
            for (int i = 0; i < 128; i++) requireFrame(atlas, i % 16 * 64, i / 16 * 64, 64, 64);
            int shell = 0;
            for (int stage = 0; stage <= 3; stage++) {
                for (int stored = cost(stage); stored <= CAPACITY; stored++) {
                    for (int f = 0; f < 6; f++, shell++) {
                        requireFrame(atlas, shell % 16 * 64, 512 + shell / 16 * 40, 64, 40);
                    }
                }
            }
            require(shell == 28 * 6, "Six frames per affordable chamber state");
            for (int i = 0; i < 6 * UNIT; i++) requireFrame(atlas, i * 16, 960, 16, 16);
            for (int i = 0; i < 6; i++) requireFrame(atlas, i * 16, 976, 16, 32);
        }
    }

    public static void main(String[] args) throws IOException {
        checkHeartlock();
        for (int energy = 0; energy <= CAPACITY; energy++) {
            int sounds = 0;
            for (int age = 0; age < 80; age++) {
                int stage = tier(age, energy);
                require(cost(stage) <= energy, "overdraw");
                if (clicks(age, energy)) sounds++;
                require(sounds == stage, "one cue for each accessible charge");
            }
            require(sounds == energy / UNIT, "stop at affordable tier");
        }
        require(tier(4,12)==0 && tier(5,12)==1 && tier(13,12)==2 && tier(23,12)==3, "windups");
        require(tier(-1,12)==0 && tier(3,8)==0 && tier(4,4)==0, "idle and R taps do not spend heat");
        require(tier(22,8)==2 && tier(35,8)==2 && tier(35,12)==3, "held R respects stored heat");
        require(pellets(1)==5 && direct(1)==20 && direct(0)==15, "fang count and damage");
        require(FAN_LIMIT==3 && fanProgress(1)==0 && fanProgress(4.5)==.5 && fanProgress(7)==1,
                "rear fragments follow the bite, arriving at the damage tick");
        require(speed(2) * 20 == 51 && speed(0) * 20 == 60, "flight speeds");
        require(direct(3) + collapseDamage(SUN_LIFE) == 3 * direct(1), "single-target budget");
        require(direct(2) == 1.9f * direct(1), "primary hit");
        require(reward(2,true,false,false,false)==2 && reward(2,false,true,true,true)==0, "refund");
        require(reward(1,true,true,true,true)==0 && reward(3,true,true,true,true)==0, "no loop");
        require(reward(0,false,false,false,true)==0 && reward(0,true,true,true,true)==3, "one bonus");
        for (int mode = 0; mode < 3; mode++) {
            int energy = 0, shots = 0;
            while (energy < CAPACITY && shots < 10) {
                energy = clamp(energy + reward(0,true,mode==1 && shots>0,false,mode==2));
                shots++;
            }
            require(shots == 6 - mode, "cold / burning / hot");
        }
        require(SUN_LIFE==70 && SUN_GROWTH==60 && SUN_LIMIT==8, "half second at full power");
        require(radius(0)==2 && radius(30)==5 && radius(60)==8 && radius(80)==8, "bounded sun");
        require(collapseDamage(0)==28 && collapseDamage(30)==34 && collapseDamage(60)==40,
                "early, mid and late claw damage");
        for (int t=1;t<=SUN_LIFE;t++) {
            require(radius(t)>=radius(t-1) && collapseDamage(t)>=collapseDamage(t-1), "monotonic growth");
            require(Math.abs(collapseDamage(t)-(24+2*radius(t))) < .00001, "damage matches displayed radius");
        }
    }
}
