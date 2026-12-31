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
        throw new AssertionError("Empty atlas frame at " + x + ", " + y);
    }

    private static BufferedImage atlas(String path) throws IOException {
        try (var input = CinderFlowChecks.class.getResourceAsStream(
                "/assets/draconic_arsenal/textures/" + path + ".png")) {
            require(input != null, "Missing texture " + path);
            var atlas = ImageIO.read(input);
            require(atlas.getWidth() == 1024 && atlas.getHeight() == 1024, "Atlas dimensions " + path);
            return atlas;
        }
    }

    private static void checkEruption() throws IOException {
        // Both hands use the same 82-pixel region with opposite sampling directions.
        var hand = atlas("gui/cinder_grasp");
        for (int i=0; i<100; i++) requireFrame(hand, i%10*100+9, i/10*100, 82, 98);
        var effects = atlas("effect/cinder_eruption");
        requireFrame(effects,8,8,1,1);
        for (int i=0; i<16; i++) requireFrame(effects,i*32,32,32,48);
        for (int i=0; i<8; i++) {
            for (int y=96; y<=352; y+=128) requireFrame(effects,i*128,y,128,128);
            requireFrame(effects,i*96,480,96,96);
            for (int y=576; y<656; y+=16) requireFrame(effects,i*16,y,16,16);
        }
        require(fallClock(61,-1)<0 && fallClock(62,-1)==0, "automatic windup");
        require(fallClock(70,0)==DROP && fallClock(70,1)==DROP+1, "impact at automatic close");
        for (int held=0; held<=SUN_LIFE; held++) {
            double clock=fallClock(held,0);
            require(clock==Math.max(0,fallClock(held,-1)), "no rewind on early close");
            for (int i=1; i<=16; i++) {
                double next=fallClock(held,i/4.0);
                require(next>clock, "continuous follow-through");
                clock=next;
            }
            require(clock>=DROP, "manual follow-through at most four ticks");
        }
    }

    private static void checkHeartlock() throws IOException {
        var atlas = atlas("gui/cinder_heartlock");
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

    public static void main(String[] args) throws IOException {
        checkHeartlock();
        checkEruption();
        for (int energy = 0; energy <= CAPACITY; energy++) {
            int previous = 0;
            for (int age = 0; age < 80; age++) {
                int stage = tier(age, energy);
                require(cost(stage) <= energy, "overdraw");
                require(stage >= previous && stage <= previous + 1, "select tiers in order");
                previous = stage;
            }
            require(previous == energy / UNIT, "stop at affordable tier");
        }
        require(tier(-1,12)==0 && tier(0,12)==1 && tier(8,12)==1, "idle, same-tick tap and short press");
        require(tier(9,12)==2 && tier(17,12)==2 && tier(18,12)==3, "0.45 and 0.9 second thresholds");
        require(tier(0,3)==0 && tier(35,3)==0 && tier(35,7)==1 && tier(35,11)==2,
                "held R respects stored heat");
        for (int heat=0; heat<=CAPACITY; heat++) {
            for (int incoming=0; incoming<=CAPACITY; incoming++) {
                int gain = accepted(heat,incoming);
                require(heat+gain==Math.min(heat+incoming,CAPACITY), "automatic return fills available space");
                require(incoming-gain==Math.max(0,heat+incoming-CAPACITY), "only overflow remains outside");
            }
        }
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
