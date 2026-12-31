package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.draconicarsenal.CinderFlow;
import dev.draconicarsenal.CinderVolley;
import dev.draconicarsenal.DraconicArsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static java.lang.Math.*;

/** All geometry is relative to the volley. The anchor stays at the original firing position. */
final class CinderEruption {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID, "textures/effect/cinder_eruption.png");
    private static final RenderType TYPE = RenderType.entityTranslucentEmissive(TEXTURE);
    private static final Vec3 UP = new Vec3(0,1,0);
    private static final double TAU = PI*2;
    private static final int[] FIRE = {0x922419,0xd13914,0xff6716,0xffad28,0xffdf68,0xffefad};
    private static final int[] ROCK = {0x251924,0x392633,0x49323a,0x62464a,0x95655b};
    private static final double[] ANGLES = {.48,1.20,2.00};
    private final VertexConsumer buffer;
    private final Matrix4f pose;
    private final Vec3 eye;

    CinderEruption(MultiBufferSource buffers, Matrix4f pose, Vec3 eye) {
        buffer = buffers.getBuffer(TYPE);
        this.pose = pose;
        this.eye = eye;
    }

    private void vertex(Vec3 p, int color, int opacity, double u, double v) {
        buffer.vertex(pose,(float)p.x,(float)p.y,(float)p.z)
                .color(color>>16&255,color>>8&255,color&255,opacity)
                .uv((float)(u/1024),(float)(v/1024))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        vertex(a,rgb,255,8,8);
        vertex(b,rgb,255,8,8);
        vertex(c,rgb,255,8,8);
        vertex(d,rgb,255,8,8);
    }

    private void tile(Vec3 p, Vec3 right, Vec3 up, int u, int v, int w, int h, int alpha) {
        if (alpha<=0) return;
        Vec3 a = p.subtract(right), b = p.add(right);
        vertex(a.add(up),0xffffff,alpha,u+.05,v+.05);
        vertex(a.subtract(up),0xffffff,alpha,u+.05,v+h-.05);
        vertex(b.subtract(up),0xffffff,alpha,u+w-.05,v+h-.05);
        vertex(b.add(up),0xffffff,alpha,u+w-.05,v+.05);
    }

    private static double unit(double f) { return Mth.clamp(f,0,1); }
    private static double ease(double f) { f=unit(f); return f*f*(3-2*f); }
    private static Vec3 radial(double a) { return new Vec3(sin(a),0,cos(a)); }
    private static Vec3 at(Vec3 p, double a, double r, double h) { return p.add(sin(a)*r,h,cos(a)*r); }

    private void spark(Vec3 p, double size, int color) {
        Vec3 n=eye.subtract(p);
        size=min(size,n.length()*.018);
        Vec3 x=StormAtlas.right(n).scale(size), y=n.normalize().cross(x);
        quad(p.subtract(x).add(y),p.subtract(x).subtract(y),p.add(x).subtract(y),p.add(x).add(y),color);
    }

    private void flame(Vec3 root,double height,double tick,int seed) {
        height=min(height,eye.distanceTo(root)*.40);
        if (height<.045) return;
        Vec3 side=StormAtlas.right(eye.subtract(root));
        tile(root.add(0,height*.37,0),side.scale(height*.32),UP.scale(height*.5),
                ((int)(tick*.75)+seed*7 & 15)*32,32,32,48,255);
    }

    void render(CinderVolley v, float partial) {
        Vec3 base=v.contact();
        double age=max(0,v.impactAge()+partial);
        double closed=v.collapsed()?max(0,v.closedAge()+partial):-1;
        double held=closed<0?age:max(0,age-closed);
        double power=CinderFlow.growth(held), range=CinderFlow.radius(held);
        double clock=CinderFlow.fallClock(held,closed);
        double direction=atan2(v.velocity(0).x,v.velocity(0).z);
        boolean detail=eye.distanceToSqr(base)<32*32
                && Minecraft.getInstance().options.particles().get()==ParticleStatus.ALL;
        int frame=(int)(age*.64)&7;
        if (closed>=0 && clock<CinderFlow.DROP) {
            // An early R already deals damage. Show a contact wave during the short follow-through.
            ring(base,range,closed,4);
        }
        double after=clock-CinderFlow.DROP;
        if (after<14) {
            double size=range*64/61;
            tile(base,radial(direction+PI/2).scale(size),radial(direction).scale(size),
                    frame*128,96,128,128,(int)(255*(1-ease((after-3)/11))));
        }
        if (after>=0) {
            impact(base,range,power,after,age,detail);
            return;
        }
        double fall=pow(unit((clock-1.56)/6.44),1.83);
        double r=range*(1-.96*ease((clock-1.04)/6.72));
        for (int j=0;j<3;j++) {
            double length=(j==1?1.16:j==0?.85:.94)*(1.12+1.92*power)*ease((age-j*3.1)/7);
            double fold=1-.95*ease((fall-.35)/.48);
            for (int s=-1;s<=1;s+=2) {
                double a=direction+s*ANGLES[j];
                Vec3 root=at(base,a,r,.03);
                talon(root,radial(a),length*fold,age,j,detail);
                double pulse=(age-54-.94*j)/8.4;
                if (pulse>0 && pulse<1) {
                    for (int q=0;q<6;q++) {
                        double u=unit(pulse-.021*q);
                        spark(at(base,a+.033*sin(18*u),range*(1-u),.09+.13*sin(PI*u)),.11-q*.014,FIRE[5-q]);
                    }
                }
            }
        }
        for (int i=0;i<32;i+=detail?1:2) {
            double a=i*TAU/32;
            Vec3 p=at(base,a,range,0);
            flame(p,(.28+.32*power)*(.87+.34*sin(age*.49+i*7))*ease(age/4),age,i);
            if (detail && i%3==0) rubble(p,.11+.045*sin(i),a,0);
        }
        double y=.3+5.15*(.54*ease(age/13)+.46*ease((age-10.6)/44))*(1-fall)
                +.67*fall*power+.32*ease(clock/1.6)*(1-fall)+.051*sin(age*.2);
        Vec3 core=base.add(0,y,0);
        if (age<6) ring(base,2,age,6);
        if (detail && clock<0) {
            for (int j=0;j<21;j++) {
                double u=(age*(.023+.0024*(j%4))+j*.618)%1;
                double angle=j*2.4+u*1.95;
                Vec3 chunk=at(base,angle,range*(.86-.53*u),.25).lerp(core,pow(u,1.13));
                if (j%3==0) rubble(chunk,.075+.044*(j%4),age*.15+angle,.53);
                else spark(chunk,.046,FIRE[1+j%4]);
            }
        }
        double radius=min(.35+power*1.08,eye.distanceTo(core)*.27);
        meteor(core,radius,age,power,fall,detail);
    }

    private void talon(Vec3 root,Vec3 outward,double h,double age,int index,boolean detail) {
        h=min(h,eye.distanceTo(root)*.56);
        if (h<.12) return;
        // Keep tips pointing inward. Near end-on views turn the planes slightly to show their profile.
        Vec3 view=StormAtlas.right(eye.subtract(root));
        double facing=outward.dot(view);
        Vec3 right=outward.add(view.scale(copySign(.32,facing))).normalize();
        double w=h*.78;
        Vec3 up=UP.scale(h*.70);
        Vec3 center=root.add(0,h*.635,0).subtract(right.scale(w*.125));
        int tile=(((int)(age*.68)+index*2)&7)*96;
        tile(center,right.scale(w),up,tile,480,96,96,255);
        // Broken basalt under each joint anchors the moving claw to the ground.
        Vec3 across=outward.cross(UP);
        for (int k=-1;k<=1;k++) {
            Vec3 p=root.add(across.scale(h*.12*k));
            rubble(p,h*(.116+.027*cos(3*k+index)),index+k*.79,.15);
            if (detail) flame(p.add(outward.scale(h*.16)),h*(.36+.09*k),age,index+k+1);
        }
    }

    // Project six subdivided cube faces onto an irregular sphere once, then rotate the solid shell.
    private record Plate(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 normal,double height,double delay) {}
    private static final List<Plate> SHELL=buildShell();

    private static Vec3 corner(int axis, int sign, int x, int y) {
        Vec3 p=switch(axis) {
            case 0 -> new Vec3(sign*3,x,y);
            case 1 -> new Vec3(y,sign*3,x);
            default -> new Vec3(x,y,sign*3);
        };
        double key=p.x*14.7+p.y*5.13+p.z*7.86;
        p=p.add(abs(p.x)<2?.74*sin(key):0,abs(p.y)<2?.73*cos(key*3):0,abs(p.z)<2?.76*sin(key*1.3):0);
        return p.normalize().scale(.87+.067*cos(key*4)).add(p.scale(.13/3));
    }

    private static List<Plate> buildShell() {
        var panels=new ArrayList<Plate>();
        var random=new Random(105);
        for(int axis=0;axis<3;axis++) for(int sign=-1;sign<=1;sign+=2) {
            for(int i=-3;i<3;i+=2) for(int j=-3;j<3;j+=2) {
                Vec3 a=corner(axis,sign,i,j),b=corner(axis,sign,i+2,j);
                Vec3 c=corner(axis,sign,i+2,j+2),d=corner(axis,sign,i,j+2);
                Vec3 normal=a.add(b).add(c).add(d).normalize();
                panels.add(new Plate(a,b,c,d,normal,1.01+.156*random.nextDouble(),random.nextDouble()));
            }
        }
        return List.copyOf(panels);
    }

    private void meteor(Vec3 center,double r,double age,double power,double fall,boolean detail) {
        if (r<.05) return;
        float yaw=(float)(.51+age*.016+fall*.18), pitch=(float)(-.29+.28*sin(age*.08)+.38*fall);
        Vec3 view=eye.subtract(center).normalize();
        // Independent basalt plates close around a molten core. Shared corners seal the inner surface.
        for(Plate plate:SHELL) {
            Vec3 normal=plate.normal.yRot(yaw).xRot(pitch);
            if (normal.dot(view)<-.22) continue;
            Vec3 a=center.add(plate.a.yRot(yaw).xRot(pitch).scale(r));
            Vec3 b=center.add(plate.b.yRot(yaw).xRot(pitch).scale(r));
            Vec3 c=center.add(plate.c.yRot(yaw).xRot(pitch).scale(r));
            Vec3 d=center.add(plate.d.yRot(yaw).xRot(pitch).scale(r));
            int heat=(int)(plate.delay*4+age*.16)&3;
            quad(a,b,c,d,FIRE[(power>.68?1:2)+heat]);
            double formed=ease((power-.04-plate.delay*.55)/.28);
            if (formed<.04) continue;
            double offset=1-formed;
            Vec3 lift=normal.scale(r*(plate.height-1+offset*1.2)).add(0,-offset*r*.85,0);
            Vec3 mid=a.add(b).add(c).add(d).scale(.25);
            double gap=.075+.065*sin(plate.delay*31)+offset*.54;
            a=a.lerp(mid,gap).add(lift);
            b=b.lerp(mid,gap).add(lift);
            c=c.lerp(mid,gap).add(lift);
            d=d.lerp(mid,gap).add(lift);
            int shade=Mth.clamp((int)(1.81+normal.y*1.42-normal.x*.71+plate.delay*.89),0,4);
            double u=((int)(plate.delay*8))*16, v=576+shade*16;
            vertex(a,0xffffff,255,u+.05,v+.05);
            vertex(b,0xffffff,255,u+15.95,v+.05);
            vertex(c,0xffffff,255,u+15.95,v+15.95);
            vertex(d,0xffffff,255,u+.05,v+15.95);
            if (detail && formed>.72) {
                Vec3 lip=normal.scale(-.068*r);
                quad(a,b,b.add(lip),a.add(lip),ROCK[1]);
                quad(b,c,c.add(lip),b.add(lip),FIRE[heat/2]);
                quad(c,d,d.add(lip),c.add(lip),ROCK[0]);
                quad(d,a,a.add(lip),d.add(lip),ROCK[1]);
            }
        }
        int count=detail?10:5;
        for(int j=0;j<count;j++) {
            double angle=TAU*j/count+age*.043;
            Vec3 p=at(center,angle,r*.68,r*.62);
            flame(p,r*(.79+.45*pow(sin(j*2.7+age*.33),2)+2.87*fall),age,j);
            if (detail) {
                double a=age*.04+j*2.4;
                Vec3 side=StormAtlas.right(view);
                Vec3 chip=center.add(side.scale(cos(a)*r*1.42)).add(0,r*sin(a)*1.32,0);
                double offset=fall*(.35+(j%4)*.7);
                chip=chip.add(0,r*offset,0);
                if (j%3==0) rubble(chip,r*(.09+.04*sin(j)),a,.4);
                else spark(chip,.046,FIRE[2+j%4]);
                if (power>.14) {
                    // Chipped edges interrupt the silhouette even at full charge.
                    double b=a+.58;
                    Vec3 p2=center.add(side.scale(cos(b)*r*1.07)).add(0,r*sin(b)*1.04,0);
                    rubble(p2,r*(.074+.036*cos(j)),b,.66);
                    spark(p2.add(0,.08*r,0),.029,FIRE[3]);
                }
            }
        }
    }

    private void rubble(Vec3 p,double size,double angle,double heat) {
        size=min(size,eye.distanceTo(p)*.07);
        if (size<.009) return;
        Vec3 x=radial(angle).scale(size),z=x.cross(UP);
        Vec3 y=UP.scale(size*.86).add(x.scale(.34));
        Vec3 a=p.subtract(x),b=p.add(z),c=p.add(x),d=p.subtract(z);
        quad(a.add(y),b.add(y),c.add(y),d.add(y),heat>.6?FIRE[2]:ROCK[3]);
        quad(a.add(y),b.add(y),b.subtract(y),a.subtract(y),ROCK[1]);
        quad(b.add(y),c.add(y),c.subtract(y),b.subtract(y),heat>.65?FIRE[1]:ROCK[2]);
        quad(c.add(y),d.add(y),d.subtract(y),c.subtract(y),ROCK[0]);
        quad(d.add(y),a.add(y),a.subtract(y),d.subtract(y),ROCK[2]);
        quad(a.subtract(y),b.subtract(y),c.subtract(y),d.subtract(y),ROCK[0]);
    }

    private void ring(Vec3 base,double range,double age,double life) {
        if (age<0 || age>=life) return;
        double u=age/life, r=range*(.12+.88*(1-pow(1-u,3)));
        tile(base.add(0,.045+.12*(1-u),0),new Vec3(r,0,0),new Vec3(0,0,r),
                (int)(u*8)*128,224,128,128,255);
    }

    private void impact(Vec3 base,double range,double power,double t,double age,boolean detail) {
        double scale=.6+.4*power;
        if (t<1.5) {
            double r=(.35+1.08*power)*(1-t*.11);
            meteor(base.add(0,r*.39,0),min(r,.27*eye.distanceTo(base)),age,power,1-t*.63,detail);
            ring(base,range*.45,t,2);
            return;
        }
        t-=1.5;
        ring(base,range,t,8);
        if(detail) ring(base,range*.81,t-1.8,9.8);
        if(t<10) {
            Vec3 side=StormAtlas.right(eye.subtract(base));
            double size=min(3.55*scale,eye.distanceTo(base)*.34);
            Vec3 p=base.add(0,.80*size,0);
            int frame=(int)(t*.8);
            tile(p,side.scale(size),UP.scale(size),frame*128,352,128,128,255);
            for (int i=0;i<24;i+=detail?1:3) {
                double u=t/10;
                Vec3 tip=at(base,i*TAU/24,range*(.11+.89*(1-pow(1-u,3))),0);
                flame(tip,scale*(.99+.54*sin(i*7))*(1-u),t,i);
            }
        }
        // Independent deterministic arcs. The large chunks settle after the hot fragments.
        for(int i=0;i<48;i+=detail?1:3) {
            double angle=i*2.39996, life=9.2+(i*13%21)*.53;
            double u=t/life;
            if (u>=1) continue;
            double reach=range*(.31+.62*((i*19)%31)/30);
            double height=scale*(.8+life*life*(.006+.007*((i*31)%17)/16));
            Vec3 chip=at(base,angle,u*reach,.12+height*4*u*(1-u));
            if (i%4==0) {
                rubble(chip,(.12+.055*cos(i*7))*scale*(1-u*.52),angle+u*7,.78-u*.53);
                if (detail) flame(chip,.38*scale*(1-u),t,i);
            } else spark(chip,.079*scale*(1-u*.5),FIRE[2+i%4]);
        }
        if (detail && t<8) {
            for(int i=0;i<11;i++) {
                double u=unit((t-.22*(i%3))/7.3);
                double rise=sin(PI*u);
                Vec3 root=at(base,i*2.4,scale*(.74+1.95*u),.06);
                flame(root,scale*rise*(1.24+.47*cos(i*11)),t,i);
            }
        }
        if (detail && t>4 && t<20) {
            for(int i=0;i<15;i++) {
                double u=(t-4)/16;
                Vec3 p=at(base,i*2.41,range*(.25+.10*(i%7)),0);
                if (i%2==0) flame(p,.81*(1-u),t,i);
                spark(p.add(0,u*(1.3+i%4*.5),0),.135*(1-u)*unit(u*6),ROCK[1+i%2]);
            }
        }
    }
}
