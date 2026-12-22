package ru.partfit.demo

import kotlin.math.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Slot(val length:Double,val offset:Double,val start:Double,val found:Boolean)

// Pixel coordinates refer to the selected upright part. Search a slightly tilted dark
// run with brighter material on both sides. No network or pretrained model required.
fun detect(gray:IntArray,w:Int,h:Int):Slot {
    val dx=max(2,w/12)
    var best=0.0
    var result=Slot(.56,.82,.22,false)
    for (tilt in -4..4) for (column in dx+1 until w-dx-1) {
        var from=0; var count=0; var score=0.0; var end=0
        for (row in 0..h+3) {
            val x=column+((row.toDouble()/h-.5)*tilt*w/24).roundToInt()
            var contrast=0
            if (row<h && x>=dx && x<w-dx) {
                val k=row*w+x
                contrast=min(gray[k-dx],gray[k+dx])-gray[k]
            }
            if(contrast>=14) {
                if(count==0) from=row
                end=row; count++; score+=min(contrast,85)
            } else if(row-end>=4 && count>0) {
                val fraction=(end-from+1.0)/h
                val quality=score*count/(end-from+1.0)
                if(quality>best && fraction in .25.. .88 && count>h*.20) {
                    best=quality
                    result=Slot(fraction,column.toDouble()/w,from.toDouble()/h,true)
                }
                count=0;score=0.0
            }
        }
    }
    return result
}

data class Params(val length:Double=55.0,val width:Double=33.0,val plate:Double=1.6,
    val smallH:Double=1.0,val smallW:Double=8.0,val bigH:Double=7.0,val bigW:Double=10.0,
    val slit:Double=31.0,val slitWidth:Double=1.5,val margin:Double=5.0,
    val smallPos:Double=11.0,val wall:Double=1.2,val lip:Double=.6,val shift:Double=0.0) {
    fun check(){
        require(length in 20.0..200.0 && width in 9.0..150.0 && plate in .5..8.0){"Проверьте длину, ширину и толщину пластины"}
        require(smallH in .4..25.0 && bigH in .4..25.0 && wall in .5..4.0 && lip in 0.0..3.0){"Проверьте высоту, толщину и вылет креплений"}
        require(smallW>=1 && bigW>=1 && smallPos-smallW/2>=1.5 && smallPos+smallW/2<length/2-.2 && bigW<length-3){"Крепления не помещаются на пластине"}
        require(slit>=1 && slitWidth>=.4 && slit/2+abs(shift)<=length/2-1.0 && margin-slitWidth/2>wall+.3 && margin+slitWidth/2<width-wall-.3){"Прорезь пересекает край или крепление. Исправьте отступ и размеры"}
    }
}
data class V(val x:Double,val y:Double,val z:Double) {
    operator fun minus(v:V)=V(x-v.x,y-v.y,z-v.z)
    fun cross(v:V)=V(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x)
    fun unit():V { val k=sqrt(x*x+y*y+z*z);return V(x/k,y/k,z/k) }
}
data class Face(val a:V,val b:V,val c:V,val part:Int) {
    val normal=(b-a).cross(c-a).unit()
}
fun mesh(p:Params):List<Face> = with(p) {
    check()
    val out=ArrayList<Face>()
    val mid=length/2; val slotY=width-margin
    val sx=mid+shift-slit/2;val ex=mid+shift+slit/2
    val sy=slotY-slitWidth/2;val ey=slotY+slitWidth/2
    val hookS=plate+smallH-min(.7,smallH*.5);val hookB=plate+bigH-min(.9,bigH*.5)
    fun levels(vararg v:Double)=v.map{round(it*10000)/10000+0.0}.distinct().sorted()
    val xs=levels(0.0,length,sx,ex,smallPos-smallW/2,smallPos+smallW/2,
        length-smallPos-smallW/2,length-smallPos+smallW/2,mid-bigW/2,mid+bigW/2,1.0,length-1)
    val ys=levels(-lip,0.0,wall,sy,ey,width-wall,width,width+lip)
    val zs=levels(0.0,plate,hookS,hookB,plate+smallH,plate+bigH)
    fun type(i:Int,j:Int,k:Int):Int{
        if(i !in 0 until xs.lastIndex || j !in 0 until ys.lastIndex || k !in 0 until zs.lastIndex)return 0
        val x=(xs[i]+xs[i+1])/2;val y=(ys[j]+ys[j+1])/2;val z=(zs[k]+zs[k+1])/2
        if(z<plate)return if(y>0 && y<width && !(x in sx..ex && y in sy..ey))1 else 0
        if(z<plate+smallH && y<wall && (y>=0 || z>=hookS) &&
            (abs(x-smallPos)<smallW/2 || abs(x-length+smallPos)<smallW/2))return 2
        if(z<plate+bigH && y>width-wall && (y<=width || z>=hookB) && abs(x-mid)<bigW/2)return 3
        return 0
    }
    // A common grid gives all shared faces matching vertices. Emit only the skin.
    for(i in 0 until xs.lastIndex)for(j in 0 until ys.lastIndex)for(k in 0 until zs.lastIndex){
        val id=type(i,j,k);if(id==0)continue
        fun v(n:Int):V {
            val x=xs[i+(n and 1)];var y=ys[j+((n shr 1) and 1)]
            if(x==0.0 || abs(x-length)<.0001) {
                val bevel=min(.8,wall*.65)
                if(y==0.0)y=bevel else if(abs(y-width)<.0001)y-=bevel
            }
            return V(x,y,zs[k+(n shr 2)])
        }
        fun quad(a:Int,b:Int,c:Int,d:Int){
            out.add(Face(v(a),v(b),v(c),id));out.add(Face(v(a),v(c),v(d),id))
        }
        if(type(i-1,j,k)==0)quad(0,4,6,2)
        if(type(i+1,j,k)==0)quad(1,3,7,5)
        if(type(i,j-1,k)==0)quad(0,1,5,4)
        if(type(i,j+1,k)==0)quad(2,6,7,3)
        if(type(i,j,k-1)==0)quad(0,2,3,1)
        if(type(i,j,k+1)==0)quad(4,5,7,6)
    }
    out
}
fun stl(faces:List<Face>):ByteArray {
    val buf=ByteBuffer.allocate(84+50*faces.size).order(ByteOrder.LITTLE_ENDIAN)
    buf.put("PartFit | AA keyboard cover | millimetres".toByteArray())
    buf.position(80);buf.putInt(faces.size)
    for(f in faces){
        for(v in listOf(f.normal,f.a,f.b,f.c)){
            buf.putFloat(v.x.toFloat());buf.putFloat(v.y.toFloat());buf.putFloat(v.z.toFloat())
        }
        buf.putShort(0)
    }
    return buf.array()
}
