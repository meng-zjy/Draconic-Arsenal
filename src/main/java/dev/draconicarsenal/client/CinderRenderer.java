package dev.draconicarsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.draconicarsenal.CinderFlow;
import dev.draconicarsenal.CinderVolley;
import dev.draconicarsenal.DraconicArsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Full-bright pixels with a world-space perimeter. All offsets are relative to the launch position. */
final class CinderRenderer extends EntityRenderer<CinderVolley> {
    private static final ResourceLocation SHELL = texture(2), SUN = texture(3);
    private static final Vec3 UP = new Vec3(0,1,0);
    private static final int HOT=0xfff8b0, GOLD=0xffb42c, FLAME=0xff6717, RED=0xb33216;

    CinderRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    private static ResourceLocation texture(int i) {
        return ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID,"textures/effect/cinder_core_"+i+".png");
    }
    @Override public ResourceLocation getTextureLocation(CinderVolley v) {
        return v.tier()==2 ? SHELL : SUN;
    }

    private Vec3 muzzle(CinderVolley v, Vec3 eye, float partial) {
        if (!(v.level().getEntity(v.ownerId()) instanceof Player p)) return Vec3.ZERO;
        var mc = Minecraft.getInstance();
        Vec3 forward = p.getViewVector(partial);
        Vec3 right = Vec3.directionFromRotation(0,p.getViewYRot(partial)).cross(UP);
        if (p == mc.player && !entityRenderDispatcher.camera.isDetached()
                && p.getMainHandItem().is(DraconicArsenal.CINDERMAW.get())) {
            Vec3 screen = CinderHand.muzzle(mc.player,partial);
            double scale = .8 / Math.max(.5,RenderSystem.getProjectionMatrix().m11());
            return eye.add(forward.scale(.8)).add(right.scale(screen.x*scale))
                    .add(right.cross(forward).scale(screen.y*scale));
        }
        return p.getEyePosition(partial).subtract(v.position()).add(forward.scale(.83))
                .add(right.scale(p.getMainArm()==HumanoidArm.RIGHT?.28:-.28)).add(0,-.22,0);
    }

    // Fade out the cosmetic muzzle offset before mid-range. Keep the tail on that same path.
    private static Vec3 path(Vec3 start, Vec3 velocity, double time) {
        return velocity.scale(time).add(start.scale(Math.max(0,1-time/2.5)));
    }

    @Override public void render(CinderVolley v, float yaw, float partial, PoseStack stack,
                                  MultiBufferSource source, int light) {
        Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(v.position());
        var batch = new Batch(source.getBuffer(RenderType.entityTranslucentEmissive(getTextureLocation(v))),
                stack.last().pose(),eye);
        float age = Math.max(0,v.flightAge()-1+partial);
        if (v.recall()) {
            Vec3 dest = muzzle(v,eye,partial);
            for (int j=0;j<10;j++) {
                double u = (age-j*.17)/6;
                if (u<0 || u>1) continue;
                double wave = Math.sin(u*Math.PI);
                Vec3 spot = dest.scale(1-(1-u)*(1-u)).add(v.refund()?0:.42*wave*Math.sin(v.getId()*2.4),
                        wave*(v.refund()?-.37:.48+.095*(v.getId()%4)),0);
                double width = Math.min(.068,eye.distanceTo(spot)*(v.refund()?.009:.014));
                if (j==0) batch.face(spot,width*(v.refund()?1.25:1.6));
                else batch.dot(spot,width*(.83-.065*j),j<3?HOT:j<6?GOLD:FLAME);
            }
        } else if (v.impacted() && v.tier() >= 2) {
            if (v.tier()==3) batch.sun(v,partial);
            else {
                float elapsed = v.impactAge()+partial;
                if (elapsed < 6) batch.bite(v.contact(),elapsed);
                batch.scatter(v,elapsed,partial);
            }
        } else {
            if (v.impacted()) batch.fangHit(v.contact(),v.impactAge()+partial);
            Vec3 start = age<4 ? muzzle(v,eye,partial) : Vec3.ZERO;
            if (age<2.2) batch.burst(start,v.velocity(0).normalize(),age,v.tier());
            for (int i=0;i<v.rays();i++) {
                if (!v.flying(i)) continue;
                Vec3 vel = v.velocity(i);
                if (v.tier()==1) {
                    batch.fang(start,vel,age,i);
                    continue;
                }
                Vec3 center = path(start,vel,age);
                double size = switch(v.tier()) {case 0 -> .035;case 2 -> .24;default -> .33;};
                for(int k=1;k<=8;k++) {
                    double t=age-k*(v.tier()<2?.035:.081);
                    if (t<0) break;
                    Vec3 spark = path(start,vel,t).add(0,size*.11*Math.sin(k+age*4+i),0);
                    batch.dot(spark,Math.min(size,.055*eye.distanceTo(spark))*(.56-.055*k),k<3?HOT:k<6?GOLD:RED);
                }
                size=Math.min(size,eye.distanceTo(center)*(v.tier()==0?.019:.073));
                if (v.tier()>=2) batch.face(center,size);
                else batch.dot(center,size,HOT);
            }
        }
    }

    private record Batch(VertexConsumer buffer, Matrix4f matrix, Vec3 eye) {
        void vertex(Vec3 p,int rgb,float u,float v) {
            buffer.vertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                    .color(rgb>>16&255,rgb>>8&255,rgb&255,255).uv(u,v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
        }
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
            vertex(a,color,.5f,.5f);
            vertex(b,color,.5f,.5f);
            vertex(c,color,.5f,.5f);
            vertex(d,color,.5f,.5f);
        }
        void face(Vec3 p,double size) {
            size = Math.min(size,eye.distanceTo(p)*.13);
            Vec3 n=eye.subtract(p).normalize(), x=StormAtlas.right(n).scale(size), y=n.cross(x);
            vertex(p.subtract(x).add(y),0xffffff,0,0);
            vertex(p.subtract(x).subtract(y),0xffffff,0,1);
            vertex(p.add(x).subtract(y),0xffffff,1,1);
            vertex(p.add(x).add(y),0xffffff,1,0);
        }
        void dot(Vec3 p,double size,int color) {
            size = Math.min(size,eye.distanceTo(p)*.035);
            Vec3 n=eye.subtract(p).normalize(),x=StormAtlas.right(n).scale(size),y=n.cross(x);
            quad(p.subtract(x).add(y),p.subtract(x).subtract(y),p.add(x).subtract(y),p.add(x).add(y),color);
        }
        void streak(Vec3 start, Vec3 end,double width,int color) {
            Vec3 offset=end.subtract(start).cross(eye.subtract(start)).normalize().scale(width);
            quad(start.add(offset),start.subtract(offset),end.subtract(offset),end.add(offset),color);
        }
        void burst(Vec3 start,Vec3 forward,float t,int tier) {
            Vec3 side = StormAtlas.right(forward), up = forward.cross(side);
            double strength = (1-t/2.2)*(1+.15*tier);
            for(int i=0;i<7;i++) {
                double a = i*2.4;
                double r = (.012+.038*t)*(i%3+1);
                Vec3 end = start.add(forward.scale(.05+(.2+.055*(i%3))*t))
                        .add(side.scale(r*Math.cos(a))).add(up.scale(r*Math.sin(a)));
                dot(end,.024*strength,i<2?HOT:i<5?GOLD:FLAME);
            }
        }
        // A short fan near the muzzle separates the five teeth. The far end follows each real pellet.
        Vec3 fangPoint(Vec3 start, Vec3 velocity, double t, int lane) {
            Vec3 point = path(start,velocity,t);
            if (t>=2.7) return point;
            Vec3 dir = velocity.normalize(), side = StormAtlas.right(dir), up = dir.cross(side);
            double arc = Math.sin(Math.PI*t/2.7);
            return point.add(up.scale(.23*lane*arc)).add(side.scale(.052*lane*lane*arc));
        }
        void fang(Vec3 start,Vec3 velocity,double age,int index) {
            Vec3 head = fangPoint(start,velocity,age,index-2);
            double width = Math.min(.095, eye.distanceTo(head)*.017);
            for (int i=11;i>=1;i--) {
                double t=age-i*.049;
                if (t<0) continue;
                Vec3 point=fangPoint(start,velocity,t,index-2);
                dot(point,Math.min(width,eye.distanceTo(point)*.017)*(1-.072*i),i<3?HOT:i<6?GOLD:i<9?FLAME:RED);
            }
            dot(head,width,FLAME);
            dot(head.lerp(eye,.008),width*.74,HOT);
        }
        void fangHit(Vec3 p, float t) {
            if (t<0 || t>=6) return;
            Vec3 face=p.lerp(eye,Math.min(.52,.88/Math.max(.1,eye.distanceTo(p))));
            Vec3 side=StormAtlas.right(eye.subtract(p));
            for (int i=-2; i<=2; i++) {
                double angle = i*.69;
                Vec3 dir=side.scale(Math.sin(angle)).add(0,Math.cos(angle),0);
                for (int j=0;j<9;j++) {
                    double d=.23+.24*t-j*.084;
                    if (d<.08) break;
                    Vec3 spark=face.add(dir.scale(d)).add(0,-t*t*.015,0);
                    dot(spark,(.104-.009*j)*(1-t/6),j<2?HOT:j<5?GOLD:FLAME);
                }
            }
        }

        Vec3 fragment(Vec3 from,Vec3 to,double age,int lane) {
            double u=CinderFlow.fanProgress(age);
            double rise=Math.sin(u*Math.PI);
            Vec3 side=StormAtlas.right(eye.subtract(from));
            double lateral=to.subtract(from).dot(side);
            double sign=Math.abs(lateral)<.15 ? (lane%2==0?1:-1) : Math.signum(lateral);
            return from.lerp(to,u).add(side.scale(sign*rise*.52))
                    .add(0,rise*(1.35+.28*lane),0);
        }
        void scatter(CinderVolley v,float age,float partial) {
            if (age < CinderFlow.FAN_START) return;
            Vec3 origin=v.contact();
            for (int i=0;i<CinderFlow.FAN_LIMIT;i++) {
                var target=v.fragmentTarget(i);
                if (target==null) continue;
                Vec3 to=target.getBoundingBox().getCenter().subtract(v.position())
                        .add(target.getPosition(partial).subtract(target.position()));
                if (age>=CinderFlow.FAN_HIT) {
                    Vec3 point=to.lerp(eye,Math.min(.48,.54/Math.max(.1,to.distanceTo(eye))));
                    if (age<CinderFlow.FAN_HIT+3) face(point,.46*(1-(age-CinderFlow.FAN_HIT)/3));
                    continue;
                }
                for (int j=12;j>=1;j--) {
                    double t=age-j*.135;
                    if (t<CinderFlow.FAN_START) continue;
                    dot(fragment(origin,to,t,i),.132-j*.009,j<4?HOT:j<7?GOLD:j<10?FLAME:RED);
                }
                face(fragment(origin,to,age,i),.24);
            }
        }
        void bite(Vec3 p,float t) {
            Vec3 side=StormAtlas.right(eye.subtract(p));
            Vec3 front=p.lerp(eye,Math.min(.6,.95/Math.max(.1,p.distanceTo(eye))));
            double spread=t<2?.48+.26*t:Math.max(.1,1-(t-2)*.31);
            for(int s : new int[]{-1,1}) {
                Vec3 previous = null;
                for(int i=-3;i<=3;i++) {
                    Vec3 root=front.add(side.scale(.27*i)).add(0,s*spread*(1-.052*i*i),0);
                    Vec3 tip=root.add(0,-s*(Math.abs(i)==2?.42:.22),0);
                    if(previous!=null) streak(previous,root,.085,RED);
                    streak(root,tip,.063,GOLD);
                    dot(root,.096,FLAME);
                    dot(tip,.046,HOT);
                    previous=root;
                }
            }
            if(t>=4)face(front,.32/(t-3));
        }
        void sun(CinderVolley v,float partial) {
            Vec3 p=v.contact();
            double age=v.impactAge()+partial;
            double collapse=v.collapsed()?Math.min(1,(v.closedAge()+partial)/5):0;
            double r=CinderFlow.radius(age)* (1-collapse*collapse);
            double lift=(1.72+.14*Math.sin(age*.4))*Math.min(1,age/5)*(1-collapse);
            Vec3 heart=p.add(0,lift+.44,0);
            face(heart, .35+age*.004+collapse*.2);
            for(int i=0;i<32;i++) {
                double angle=i*Math.PI/16;
                Vec3 a=p.add(Math.cos(angle)*r,0,Math.sin(angle)*r);
                Vec3 b=p.add(Math.cos(angle+.17)*r,0,Math.sin(angle+.17)*r);
                Vec3 axis=a.subtract(p).normalize().scale(.05);
                quad(a.subtract(axis),a.add(axis),b.add(axis),b.subtract(axis),i%4==0?HOT:FLAME);
                if (i%2==0) {
                    double h=.2+.09*Math.sin(age*.75+i*3);
                    Vec3 tip=a.add(0,h,0).lerp(heart,collapse*.7);
                    streak(a,tip,.043,FLAME);
                    dot(tip,.05,GOLD);
                }
                if(i%4==0) {
                    double u=(age*.036+i*.043)%1;
                    dot(a.lerp(heart,u).add(0,Math.sin(u*Math.PI)*.45,0),.045,GOLD);
                }
            }
        }
    }
}
