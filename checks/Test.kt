import ru.partfit.demo.*
import java.io.File
import kotlin.math.*
fun main(args:Array<String>){
    var p=Params()
    for(arg in args){
        val sample=File(arg).readBytes().map{it.toInt() and 255}.toIntArray()
        val s=detect(sample,100,300)
        println("$arg => $s")
        if(arg.endsWith("9.raw") && s.found) {
            fun r(x:Double)=round(x*10)/10
            p=Params(slit=r(s.length*55),margin=r(min(s.offset,1-s.offset)*33).coerceIn(2.5,16.5),shift=r((s.start+s.length/2-.5)*55))
        }
    }
    for(m in listOf(p,Params(),Params(width=16.5,margin=2.8),Params(lip=0.0),Params(smallH=2.0,bigH=2.0))){
        val f=mesh(m)
        val edges=mutableMapOf<Pair<V,V>,Int>()
        f.forEach{t->
            check(t.normal.x.isFinite())
            for(e in listOf(t.a to t.b,t.b to t.c,t.c to t.a))edges[e]=(edges[e]?:0)+1
        }
        check(edges.all{(e,n)->n==1 && edges[e.second to e.first]==1})
        check(stl(f).size==84+f.size*50)
        println("OK "+f.size+" "+m)
    }
    File("PartFit-AA.stl").writeBytes(stl(mesh(p)))
}
