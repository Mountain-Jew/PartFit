package ru.partfit.demo

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

class PhotoView(ctx:Context,val photo:Bitmap,val box:RectF):View(ctx) {
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var scale=1f; private var dx=0f;private var dy=0f
    private var active=-1
    private var lastX=0f;private var lastY=0f
    private val d=resources.displayMetrics.density
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        scale=min(w/photo.width,h/photo.height)
        dx=(w-photo.width*scale)/2;dy=(h-photo.height*scale)/2
        c.drawColor(0xff142c2b.toInt())
        ink.style=Paint.Style.FILL
        c.drawBitmap(photo,null,RectF(dx,dy,w-dx,h-dy),ink)
        val r=RectF(dx+box.left*scale,dy+box.top*scale,dx+box.right*scale,dy+box.bottom*scale)
        ink.color=0x56061115
        c.drawRect(0f,0f,w,r.top,ink);c.drawRect(0f,r.bottom,w,h,ink)
        c.drawRect(0f,r.top,r.left,r.bottom,ink);c.drawRect(r.right,r.top,w,r.bottom,ink)
        ink.style=Paint.Style.STROKE;ink.strokeWidth=1.6f*d;ink.color=0xff68ffcf.toInt()
        c.drawRoundRect(r,4*d,4*d,ink)
        ink.style=Paint.Style.FILL
        for(x in listOf(r.left,r.right))for(y in listOf(r.top,r.bottom))c.drawCircle(x,y,4.2f*d,ink)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val x=(e.x-dx)/scale; val y=(e.y-dy)/scale
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                val x0=if(x<box.centerX())box.left else box.right
                val y0=if(y<box.centerY())box.top else box.bottom
                active=if(hypot(x-x0,y-y0)*scale<20*d)
                    (if(x0==box.right)1 else 0)+(if(y0==box.bottom)2 else 0)
                    else if(box.contains(x,y))4 else return false
                parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE->{
                val w=photo.width.toFloat();val h=photo.height.toFloat()
                if(active==4)box.offset((x-lastX).coerceIn(-box.left,max(-box.left,w-box.right)),(y-lastY).coerceIn(-box.top,max(-box.top,h-box.bottom)))
                else{
                    if(active and 1==0)box.left=x.coerceIn(0f,box.right-8f) else box.right=x.coerceIn(box.left+8f,w)
                    if(active and 2==0)box.top=y.coerceIn(0f,box.bottom-8f) else box.bottom=y.coerceIn(box.top+8f,h)
                }
                invalidate()
            }
            else->parent.requestDisallowInterceptTouchEvent(false)
        }
        lastX=x;lastY=y;return true
    }
    fun analyze():Slot{
        val pixels=IntArray(100*300)
        for(y in 0..299)for(x in 0..99){
            val color=photo.getPixel((box.left+(x+.5f)*box.width()/100).toInt().coerceIn(0,photo.width-1),
                (box.top+(y+.5f)*box.height()/300).toInt().coerceIn(0,photo.height-1))
            pixels[y*100+x]=(Color.red(color)*30+Color.green(color)*59+Color.blue(color)*11)/100
        }
        return detect(pixels,100,300)
    }
}

class ModelView(ctx:Context,val p:Params,val faces:List<Face>):View(ctx){
    private var yaw=-.48; private var pitch=.86
    private var zoom=1f
    private var x0=0f;private var y0=0f
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    private val density=resources.displayMetrics.density
    private val pinch=ScaleGestureDetector(ctx,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean{
            zoom=(zoom*detector.scaleFactor).coerceIn(.5f,3.0f);invalidate();return true
        }
    })
    fun reset(){yaw=-.48;pitch=.86;zoom=1f;invalidate()}
    fun top(){yaw=0.0;pitch=PI/2;zoom=1f;invalidate()}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        pinch.onTouchEvent(e)
        if(e.actionMasked==MotionEvent.ACTION_DOWN)parent.requestDisallowInterceptTouchEvent(true)
        if(e.actionMasked==MotionEvent.ACTION_MOVE && e.pointerCount==1){
            yaw+=(e.x-x0)/density*.013;pitch+=(e.y-y0)/density*.013;invalidate()
        }
        if(e.actionMasked==MotionEvent.ACTION_UP || e.actionMasked==MotionEvent.ACTION_CANCEL)parent.requestDisallowInterceptTouchEvent(false)
        x0=e.x;y0=e.y;return true
    }
    override fun onDraw(c:Canvas){
        c.drawColor(0xffe6f0ed.toInt())
        brush.color=0xffc7dad4.toInt();brush.style=Paint.Style.FILL
        val step=(18*density).toInt().coerceAtLeast(1)
        for(i in 0..width step step)for(j in 0..height step step)c.drawCircle(i.toFloat(),j.toFloat(),density*.8f,brush)
        val co=cos(yaw);val si=sin(yaw);val a=cos(pitch);val b=sin(pitch)
        fun project(v:V):V{
            val x=v.x-p.length/2;val y=v.y-p.width/2;val z=v.z-p.plate/2
            val ry=si*x+co*y
            return V(co*x-si*y,-b*ry-a*z,-a*ry+b*z)
        }
        val scale=zoom*min(width*.87/(abs(co)*p.length+abs(si)*(p.width+2*p.lip)),
            height*.8/(abs(b)*(abs(si)*p.length+abs(co)*(p.width+2*p.lip))+abs(a)*(p.plate+max(p.bigH,p.smallH))))
        data class Tri(val a:V,val b:V,val c:V,val color:Int)
        val tris=ArrayList<Tri>()
        for(f in faces){
            val u=project(f.a);val v=project(f.b);val w=project(f.c)
            if((v-u).cross(w-u).z>=0)continue
            val n=f.normal
            val brightness=.65+.26*abs(n.z)+.09*(n.x*si+n.y*co)
            val color=when(f.part){2->0xff9963d1.toInt();3->0xffe78a32.toInt();else->0xff25b5a0.toInt()}
            tris.add(Tri(u,v,w,Color.rgb((Color.red(color)*brightness).toInt(),(Color.green(color)*brightness).toInt(),(Color.blue(color)*brightness).toInt())))
        }
        val path=Path()
        brush.style=Paint.Style.FILL_AND_STROKE;brush.strokeWidth=.85f;brush.strokeJoin=Paint.Join.ROUND
        for(t in tris.sortedBy{it.a.z+it.b.z+it.c.z}){
            fun xx(v:V)=(width/2+scale*v.x).toFloat()
            fun yy(v:V)=(height/2+scale*(v.y+abs(a)*max(p.bigH,p.smallH)*.30)).toFloat()
            path.rewind();path.moveTo(xx(t.a),yy(t.a));path.lineTo(xx(t.b),yy(t.b));path.lineTo(xx(t.c),yy(t.c));path.close()
            brush.color=t.color;c.drawPath(path,brush)
        }
    }
}
