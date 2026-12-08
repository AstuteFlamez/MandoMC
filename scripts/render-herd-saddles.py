#!/usr/bin/env python3
"""Native OpenGL review of client-baked herd faces using recorded ModelEngine walk poses.

Inputs are produced by HerdClientBake and HerdSaddleArtProbe. The images are offline
asset reviews, not screenshots of a connected Minecraft client. No supersampling or
texture resampling: GL_NEAREST preserves the authored texels.
"""
import argparse
from ctypes import *
import json
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont


def dot(a,b): return sum(x*y for x,y in zip(a,b))
def sub(a,b): return tuple(x-y for x,y in zip(a,b))
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def unit(v):
    length=math.sqrt(dot(v,v)); return tuple(x/length for x in v) if length else (0,1,0)
def transform(m,p): return tuple(sum(m[c*4+r]*p[c] for c in range(3))+m[12+r] for r in range(3))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--baked',type=Path,required=True);parser.add_argument('--poses',type=Path,required=True)
    parser.add_argument('--output',type=Path,required=True);args=parser.parse_args();args.output.mkdir(parents=True,exist_ok=True)
    poses=json.loads(args.poses.read_text());baked={};textures={}
    for path in args.baked.glob('*.quads'):
        faces=[]
        for line in path.read_text().splitlines():
            direction,*values=line.split();numbers=list(map(float,values));faces.append([numbers[i:i+5] for i in range(0,20,5)])
        baked[path.stem]=faces;textures[path.stem]=Image.open(path.with_suffix('.png')).convert('RGBA')
    gl=CDLL('/System/Library/Frameworks/OpenGL.framework/OpenGL')
    def fn(name,result,*types):
        f=getattr(gl,name);f.restype=result;f.argtypes=types;return f
    fmt=c_void_p();count=c_int();attributes=(c_int*2)(96,0)
    assert gl.CGLChoosePixelFormat(attributes,byref(fmt),byref(count))==0
    context=c_void_p();assert gl.CGLCreateContext(fmt,None,byref(context))==0;assert gl.CGLSetCurrentContext(context)==0
    gl.glGetString.restype=c_char_p;print('Native review renderer:',gl.glGetString(0x1f01).decode())
    width,height=1200,840
    tex=c_uint();fbo=c_uint();depth=c_uint()
    gl.glGenFramebuffersEXT(1,byref(fbo));gl.glBindFramebufferEXT(0x8D40,fbo)
    gl.glGenTextures(1,byref(tex));gl.glBindTexture(0x0DE1,tex)
    gl.glTexImage2D(0x0DE1,0,0x8058,width,height,0,0x1908,0x1401,None)
    gl.glFramebufferTexture2DEXT(0x8D40,0x8CE0,0x0DE1,tex,0)
    gl.glGenRenderbuffersEXT(1,byref(depth));gl.glBindRenderbufferEXT(0x8D41,depth)
    gl.glRenderbufferStorageEXT(0x8D41,0x81A6,width,height);gl.glFramebufferRenderbufferEXT(0x8D40,0x8D00,0x8D41,depth)
    assert gl.glCheckFramebufferStatusEXT(0x8D40)==0x8CD5
    gl.glDrawBuffer(0x8CE0);gl.glReadBuffer(0x8CE0);gl.glViewport(0,0,width,height)
    gl.glMatrixMode(0x1701);gl.glLoadIdentity();fn('glOrtho',None,*([c_double]*6))(0,width,0,height,-2000,2000)
    gl.glMatrixMode(0x1700);gl.glLoadIdentity();gl.glEnable(0xB71);gl.glEnable(0x0DE1)
    gl.glEnable(0xBC0);fn('glAlphaFunc',None,c_uint,c_float)(0x204,.1)
    color=fn('glColor3f',None,c_float,c_float,c_float);uv=fn('glTexCoord2f',None,c_float,c_float);vertex=fn('glVertex3d',None,c_double,c_double,c_double)
    clear=fn('glClearColor',None,c_float,c_float,c_float,c_float)
    handles={}
    for name,image in textures.items():
        handle=c_uint();gl.glGenTextures(1,byref(handle));handles[name]=handle
        gl.glBindTexture(0x0DE1,handle)
        for flag in (0x2800,0x2801):gl.glTexParameteri(0x0DE1,flag,0x2600)
        gl.glTexParameteri(0x0DE1,0x2802,0x812f);gl.glTexParameteri(0x0DE1,0x2803,0x812f)
        gl.glTexImage2D(0x0DE1,0,0x8058,image.width,image.height,0,0x1908,0x1401,image.tobytes())
    font_path='/System/Library/Fonts/Supplemental/Arial.ttf'
    font=ImageFont.truetype(font_path,18);small=ImageFont.truetype(font_path,14)
    light=unit((-.4,.85,.45));scale=3.5

    def faces(species,frame,rider=False):
        result=[]
        for bone,state in frame[species]['bones'].items():
            name=species+'_'+bone
            if name not in baked or not state['visible']:continue
            for quad in baked[name]:
                verts=[]
                for x,y,z,u,v in quad:
                    xyz=transform(state['matrix'],tuple(n-.5 for n in (x,y,z)))
                    verts.append((*[n*16 for n in xyz],u,v))
                result.append((name,verts))
        if rider:
            data=frame[species];anchor=sub(data['mount'],data['base'])
            for quad in baked['rider']:
                # Native server rider feet are 0.6 blocks below the driver socket.
                result.append(('rider',[(16*(x+anchor[0]),16*(y+data['riderY']),16*(z+anchor[2]),u,v)for x,y,z,u,v in quad]))
        return result
    centers={}
    for s in ('bantha','dewback'):
        points=[p[:3] for _,quad in faces(s,poses[5])for p in quad]
        centers[s]=tuple((min(p[i]for p in points)+max(p[i]for p in points))/2 for i in range(3))
    def draw_scene(species,frame,mode,x,y,rider=False):
        cam=unit((1,.25,.1)) if mode=='side' else (0,1,0)
        right=unit(cross((0,1,0),cam)) if mode=='side' else (0,0,-1)
        up=cross(cam,right);center=list(centers[species])
        if mode=='side':center[1]=29 if rider else 23
        for name,quad in faces(species,frame,rider):
            gl.glBindTexture(0x0DE1,handles[name]);normal=unit(cross(sub(quad[1][:3],quad[0][:3]),sub(quad[2][:3],quad[0][:3])))
            shade=.73+.30*max(-.1,dot(normal,light));color(shade,shade,shade);gl.glBegin(7)
            for X,Y,Z,u,v in quad:
                p=sub((X,Y,Z),center);uv(u,v);vertex(x+300+dot(p,right)*scale,height-(y+175-dot(p,up)*scale),dot(p,cam)*scale)
            gl.glEnd()
    def read():
        gl.glFinish();buffer=(c_ubyte*(width*height*4))();gl.glReadPixels(0,0,width,height,0x1908,0x1401,buffer);assert gl.glGetError()==0
        return Image.frombytes('RGBA',(width,height),bytes(buffer)).transpose(Image.Transpose.FLIP_TOP_BOTTOM).convert('RGB')
    def start():clear(.105,.12,.145,1);gl.glClear(0x4000|0x100)
    def label(image,title,caption):
        pen=ImageDraw.Draw(image);pen.text((24,16),title,fill='#f0dfbf',font=font);pen.text((24,42),caption,fill='#aebac5',font=small)
        for x,name in [(0,'BANTHA'),(600,'DEWBACK')]:pen.text((x+24,80),name,fill='#e5d2b4',font=font)
    frame=poses[5]
    start()
    for x,s in [(0,'bantha'),(600,'dewback')]:draw_scene(s,frame,'side',x,100);draw_scene(s,frame,'top',x,490)
    sheet=read();label(sheet,'LEATHER + CLOTH SADDLES','Shipped Minecraft 26.3 baked faces / native ModelEngine pose / same physical scale in all four views')
    pen=ImageDraw.Draw(sheet)
    for x in (24,624):pen.text((x,438),'SIDE   |   two native texture pixels per model unit',fill='#aebac5',font=small);pen.text((x,795),'ABOVE   |   open front, side bolsters and rear cantle',fill='#aebac5',font=small)
    sheet.save(args.output/'saddles-side-above.png')
    start()
    for x,s in [(0,'bantha'),(600,'dewback')]:draw_scene(s,frame,'side',x,130,True)
    fit=read().crop((0,0,1200,540));label(fit,'RIDER FIT','Actual seated Minecraft PlayerModel at recorded native rider height; offline geometry review')
    ImageDraw.Draw(fit).text((24,496),'Mount names, UUIDs and local origins are preserved. The front of each seat is open for the seated leg path.',fill='#aebac5',font=small)
    fit.save(args.output/'saddles-rider-fit.png')
    frames=[]
    contact=[]
    for index in range(5,81,4):
        start()
        for x,s in [(0,'bantha'),(600,'dewback')]:draw_scene(s,poses[index],'side',x,130,True)
        image=read().crop((0,0,1200,540));label(image,'NATIVE WALK POSE REVIEW','Minecraft-baked animal/saddle/player faces + recorded ModelEngine transforms / identical viewing scale')
        frames.append(image)
        if index in (5,25,45,65): contact.append(image)
    strip=Image.new('RGB',(1200,540*len(contact)))
    for i,image in enumerate(contact):strip.paste(image,(0,540*i))
    strip.save(args.output/'saddles-walk-frames.png')
    frames[0].save(args.output/'saddles-walk.gif',save_all=True,append_images=frames[1:],duration=200,loop=0,disposal=2)
    print('Wrote side/above, rider-fit and native-walk reviews to',args.output)


if __name__=='__main__':main()
