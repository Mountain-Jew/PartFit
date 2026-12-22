package ru.partfit.demo

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import android.text.InputType
import android.view.inputmethod.InputMethodManager
import android.net.Uri
import java.util.Locale
import kotlin.math.*

class MainActivity:Activity() {
    private val teal=0xff08786b.toInt()
    private val ink=0xff122e2b.toInt()
    private val gray=0xff526c68.toInt()
    private val pale=0xffddf3ec.toInt()
    private val bg=0xfff6f9f8.toInt()
    private var page=0
    private var sample=9
    private lateinit var image:Bitmap
    private lateinit var area:RectF
    private lateinit var content:LinearLayout
    private lateinit var root:LinearLayout
    private var p=Params()
    private var slot=Slot(.56,.82,.22,false)
    private var data=ByteArray(0)
    private var fields=mutableListOf<EditText>()
    private fun dp(i:Int)=(i*resources.displayMetrics.density).roundToInt()
    private fun fmt(v:Double)=String.format(Locale.US,"%.1f",v).replace('.',',')
    private fun round1(v:Double)=round(v*10)/10
    private fun rounded(color:Int,r:Int=14,stroke:Int=0)=GradientDrawable().apply{
        setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)
    }
    private fun label(t:String,size:Int=14,color:Int=ink,b:Boolean=false)=TextView(this).apply{
        text=t;textSize=size.toFloat();setTextColor(color);includeFontPadding=false
        if(b)typeface=Typeface.DEFAULT_BOLD
        setLineSpacing(0f,1.08f)
    }
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun LinearLayout.put(v:View,h:Int=-2,gap:Int=0,weight:Float=0f){
        val params=LinearLayout.LayoutParams(if(weight>0)0 else -1,if(h<0)h else dp(h),weight)
        if(orientation==LinearLayout.VERTICAL)params.topMargin=dp(gap) else params.leftMargin=dp(gap)
        addView(v,params)
    }
    private fun btn(t:String,primary:Boolean=false,selected:Boolean=false,action:()->Unit)=
        Button(this).apply{
            text=t;isAllCaps=false;textSize=if(primary)16f else 13f
            setTextColor(if(primary)Color.WHITE else teal);typeface=Typeface.DEFAULT_BOLD
            minWidth=0;minimumWidth=0;minimumHeight=0;minHeight=0
            setPadding(dp(3),0,dp(3),0)
            background=rounded(if(primary)teal else if(selected)pale else Color.WHITE,12,if(primary)0 else if(selected)teal else 0xffcbded8.toInt())
            setOnClickListener{action()}
        }
    private fun toast(t:String)=Toast.makeText(this,t,Toast.LENGTH_LONG).show()
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.statusBarColor=bg;window.navigationBarColor=Color.WHITE
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        loadSample(9)
        if(state!=null){
            val a=state.getDoubleArray("params")
            if(a!=null){p=from(a.toList());data=stl(mesh(p))}
            val id=state.getInt("sample",9)
            if(id in 8..10)loadSample(id)
            when(state.getInt("page")){2->preview();1->sizes();else->photo()}
        }else photo()
    }
    override fun onSaveInstanceState(out:Bundle){
        out.putDoubleArray("params",values().toDoubleArray());out.putInt("sample",sample);out.putInt("page",page)
        super.onSaveInstanceState(out)
    }
    private fun loadSample(id:Int){
        sample=id
        val src=assets.open("$id.webp").use{BitmapFactory.decodeStream(it)!!}
        val crop=when(id){8->Rect(363,340,455,630);9->Rect(282,293,389,641);else->Rect(373,692,491,1080)}
        val y=crop.top-55
        image=Bitmap.createBitmap(src,0,y,src.width,crop.height()+110)
        area=RectF(crop.left.toFloat(),55f,crop.right.toFloat(),55f+crop.height())
    }
    private fun screen(index:Int,title:String,desc:String,action:String,next:()->Unit){
        page=index
        currentFocus?.let{(getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(it.windowToken,0)}
        root=col();root.setBackgroundColor(bg)
        root.setOnApplyWindowInsetsListener{v,i->
            if(android.os.Build.VERSION.SDK_INT>=35){
                val ins=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(ins.left,ins.top,ins.right,ins.bottom)
            };i
        }
        val head=row();head.setPadding(dp(20),dp(12),dp(20),dp(10))
        head.addView(ImageView(this).apply{setImageDrawable(applicationInfo.loadIcon(packageManager))},dp(30),dp(30))
        head.put(label("PartFit",22,ink,true),-2,9,1f)
        head.addView(label("●  Офлайн",12,teal,true).apply{setPadding(dp(11),dp(6),dp(11),dp(6));background=rounded(pale,20)})
        root.put(head)
        val steps=row();steps.setPadding(dp(20),dp(2),dp(20),dp(6))
        listOf("1   Фото","2   Размеры","3   Модель").forEachIndexed{i,t->
            val box=col();box.put(label(t,13,if(i<=index)teal else gray,i==index))
            box.put(View(this).apply{background=rounded(if(i<=index)teal else 0xffd7e5df.toInt(),2)},3,7)
            steps.put(box,-2,if(i==0)0 else 8,1f)
        }
        root.put(steps)
        val scroll=ScrollView(this);content=col()
        content.setPadding(dp(20),dp(14),dp(20),dp(22));scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        content.put(label(title,24,ink,true));content.put(label(desc,14,gray),-2,6)
        val bottom=row();bottom.setBackgroundColor(Color.WHITE);bottom.setPadding(dp(16),dp(10),dp(16),dp(12))
        if(index>0)bottom.put(btn("Назад"){onBackPressed()},50,0,1f)
        bottom.put(btn(action,true){try{next()}catch(e:Exception){toast(e.message?:"Проверьте параметры")}},50,if(index>0)8 else 0,2.4f)
        root.put(bottom);setContentView(root)
        root.requestApplyInsets()
    }
    private fun photo(){
        val view=PhotoView(this,image,area)
        screen(0,"Крышка отсека AA","Выделите крышку рамкой. Длинная сторона должна быть вертикальной.","Определить прорезь"){
            slot=view.analyze()
            val m=round1(min(slot.offset,1-slot.offset)*p.width).coerceIn(p.wall+1.2,p.width/2)
            p=p.copy(slit=round1(slot.length*p.length),margin=m,shift=round1((slot.start+slot.length/2-.5)*p.length))
            sizes()
        }
        view.background=rounded(ink);view.clipToOutline=true
        content.put(view,if(sample==0)300 else 225,14)
        val variants=row()
        listOf("На месте","Снята","Изнутри").forEachIndexed{i,t->
            variants.put(btn(t,selected=sample==8+i){loadSample(8+i);photo()},42,if(i==0)0 else 6,1f)
        }
        content.put(variants,-2,10)
        val tools=row()
        tools.put(btn("Выбрать фото"){
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="image/*";addCategory(Intent.CATEGORY_OPENABLE)},11)
        },44,0,1.5f)
        tools.put(btn("Повернуть"){
            val m=Matrix().apply{postRotate(90f)}
            val old=image.height;image=Bitmap.createBitmap(image,0,0,image.width,image.height,m,true)
            area=RectF(old-area.bottom,area.left,old-area.top,area.right);sample=0;photo()
        },44,8,1f)
        content.put(tools,-2,9)
        content.put(label("Перемещайте рамку за центр, а её углы — для изменения размера.",13,gray),-2,12)
        content.put(label("Шаблон крышки  •  "+fmt(p.length)+" × "+fmt(p.width)+" мм",14,teal,true),-2,12)
    }
    private fun values()=listOf(p.length,p.width,p.plate,p.smallH,p.smallW,p.bigH,p.bigW,p.slit,p.slitWidth,p.margin,p.smallPos,p.wall,p.lip,p.shift)
    private fun from(a:List<Double>)=Params(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7],a[8],a[9],a[10],a[11],a[12],a[13])
    private fun sizes(){
        fields.clear()
        screen(1,"Проверьте размеры","Все значения в миллиметрах. Высота креплений отсчитывается от пластины.","Построить 3D-модель"){
            val candidate=from(fields.map{it.text.toString().trim().replace(',','.').toDoubleOrNull()?:error("Заполните все размеры числами")})
            candidate.check();p=candidate;preview()
        }
        val result=if(slot.found)"По фото: прорезь ≈ "+fmt(slot.length*p.length)+" мм. Положение и длину можно уточнить ниже." else "Прорезь не распознана уверенно. Проверьте параметры шаблона вручную."
        content.put(label(result,13,teal,true).apply{background=rounded(pale);setPadding(dp(12),dp(11),dp(12),dp(11))},-2,13)
        val vs=values()
        fun section(s:String,color:Int=ink){content.put(label(s,16,color,true),-2,17)}
        fun inputs(vararg titles:String){
            val r=row()
            for((i,t)in titles.withIndex()){
                val box=col();box.put(label(t,12,gray))
                val edit=EditText(this).apply{
                    inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
                    setSingleLine();setSelectAllOnFocus(true);textSize=17f;setTextColor(ink)
                    background=rounded(Color.WHITE,10,0xffc9dcd5.toInt());setPadding(dp(10),0,dp(5),0)
                    setText(vs[fields.size].toString());contentDescription=t
                }
                fields.add(edit);box.put(edit,45,5);r.put(box,-2,if(i==0)0 else 8,1f)
            }
            content.put(r,-2,9)
        }
        section("Пластина",teal);inputs("Длина","Ширина","Толщина")
        section("Два малых фиксатора",0xff7644a0.toInt());inputs("Высота","Ширина каждого")
        section("Центральная защёлка",0xffa65310.toInt());inputs("Высота","Ширина")
        section("Продольная прорезь");inputs("Длина","Ширина","До оси от края")
        section("Положение и профиль");inputs("До центра малого от торца","Толщина стойки")
        inputs("Вылет крючка","Сдвиг прорези ±")
        content.put(label("Значения толщины, положения и вылета приблизительные. Проверьте их на оригинале.",13,gray),-2,12)
    }
    private fun preview(){
        val faces=mesh(p);data=stl(faces)
        screen(2,"Модель крышки","Вращайте пальцем. Для масштабирования сведите или разведите два пальца.","Сохранить STL"){
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{
                addCategory(Intent.CATEGORY_OPENABLE);type="application/octet-stream";putExtra(Intent.EXTRA_TITLE,"PartFit-AA.stl")
            },12)
        }
        val view=ModelView(this,p,faces);view.background=rounded(pale);view.clipToOutline=true
        content.put(view,248,14)
        val tools=row()
        tools.put(btn("Вид сверху"){view.top()},42,0,1f)
        tools.put(btn("Сбросить вид"){view.reset()},42,8,1f)
        content.put(tools,-2,9)
        fun legend(t:String,color:Int){content.put(label("●   "+t,14,color,true),-2,10)}
        legend("Пластина   "+fmt(p.length)+" × "+fmt(p.width)+" × "+fmt(p.plate)+" мм",teal)
        legend("2 фиксатора   "+fmt(p.smallW)+" × "+fmt(p.smallH)+" мм",0xff7644a0.toInt())
        legend("Защёлка   "+fmt(p.bigW)+" × "+fmt(p.bigH)+" мм",0xffa65310.toInt())
        content.put(label("Прорезь "+fmt(p.slit)+" × "+fmt(p.slitWidth)+" мм   •   "+faces.size+" треугольников",13,gray),-2,14)
        content.put(label("Пробная модель. Перед печатью проверьте посадку и габариты в слайсере.",13,gray),-2,10)
    }
    @Deprecated("Compatibility")
    override fun onBackPressed(){when(page){2->sizes();1->photo();else->finish()}}
    @Deprecated("Compatibility")
    override fun onActivityResult(requestCode:Int,resultCode:Int,result:Intent?){
        super.onActivityResult(requestCode,resultCode,result)
        if(resultCode!=RESULT_OK)return
        val uri=result?.data?:return
        try{
            if(requestCode==11){
                val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opt)}
                require(opt.outWidth>=32 && opt.outHeight>=32){"Выберите более крупное фото"}
                opt.inJustDecodeBounds=false
                while(max(opt.outWidth,opt.outHeight)/opt.inSampleSize.coerceAtLeast(1)>1800)opt.inSampleSize=opt.inSampleSize.coerceAtLeast(1)*2
                val bmp=contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opt)}?:error("Файл не читается")
                image=bmp;sample=0;area=RectF(bmp.width*.26f,bmp.height*.12f,bmp.width*.74f,bmp.height*.88f);photo()
            }else if(requestCode==12){
                require(data.isNotEmpty())
                val out=contentResolver.openOutputStream(uri,"wt")?:error("Не удалось открыть файл")
                out.use{it.write(data)}
                toast("STL сохранён • "+data.size+" байт")
            }
        }catch(e:Exception){toast("Ошибка файла: "+e.message)}
    }
}
