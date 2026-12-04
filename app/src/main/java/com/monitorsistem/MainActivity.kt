
package com.monitorsistem
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.net.NetworkInterface
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
  lateinit var tvSuhu:TextView; lateinit var tvCpu:TextView; lateinit var tvMem:TextView
  lateinit var tvBat:TextView; lateinit var tvJaringan:TextView; lateinit var tvInfo:TextView
  lateinit var tvStorage:TextView; lateinit var tvTraffic:TextView
  val handler=Handler(Looper.getMainLooper())
  override fun onCreate(savedInstanceState:Bundle?){ super.onCreate(savedInstanceState); setContentView(R.layout.activity_main)
    tvSuhu=findViewById(R.id.tvSuhu); tvCpu=findViewById(R.id.tvCpu); tvMem=findViewById(R.id.tvMem)
    tvBat=findViewById(R.id.tvBat); tvJaringan=findViewById(R.id.tvJaringan); tvInfo=findViewById(R.id.tvInfo)
    tvStorage=findViewById(R.id.tvStorage); tvTraffic=findViewById(R.id.tvTraffic)
    findViewById<Button>(R.id.btnRefresh).setOnClickListener{ refresh() }
    refresh(); handler.postDelayed(object:Runnable{ override fun run(){ refresh(); handler.postDelayed(this,2000)}},2000)
  }
  fun refresh(){
    // 1. BATERAI REAL - suhu baterai beneran dari sensor (satuan 0.1 C)
    val batt=registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tempC = (batt?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)?:0)/10f
    val level = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)?:-1
    val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE,100)?:100
    val pct = (level*100/scale)
    val charging = batt?.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0
    val health = when(batt?.getIntExtra(BatteryManager.EXTRA_HEALTH,0)){ BatteryManager.BATTERY_HEALTH_GOOD->"Baik"; BatteryManager.BATTERY_HEALTH_OVERHEAT->"Overheat"; else->"Unknown" }
    val statusSuhu = when{ tempC<35->"Normal"; tempC<40->"Agak panas"; tempC<45->"Panas"; else->"Terlalu panas" }
    tvSuhu.text="Suhu baterai (REAL): %.1f°C - %s".format(Locale.US,tempC,statusSuhu)
    tvBat.text="Baterai: %d%% | Mengisi: %s | Kesehatan: %s | Volt: %.2fV".format(pct,if(charging)"Ya" else "Tidak",health,(batt?.getIntExtra(BatteryManager.EXTRA_VOLTAGE,0)?:0)/1000f)
    // 2. MEMORI REAL
    val am=getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi=ActivityManager.MemoryInfo(); am.getMemoryInfo(mi)
    val totalGB=mi.totalMem/1e9; val availGB=mi.availMem/1e9; val usedPct=((mi.totalMem-mi.availMem)*100.0/mi.totalMem)
    tvMem.text="Memori: %.1f%% | Terpakai %.2f GB / Total %.2f GB | Tersedia %.2f GB".format(usedPct,(mi.totalMem-mi.availMem)/1e9,totalGB,availGB)
    // 3. CPU REAL dari /proc/stat
    tvCpu.text="CPU: %s | Core: %d | Beban: %.1f%% (dari /proc/stat)".format(Build.HARDWARE, Runtime.getRuntime().availableProcessors(), readCpuLoad())
    // 4. PENYIMPANAN REAL
    val stat=StatFs(Environment.getDataDirectory().path)
    val totalS=stat.blockCountLong*stat.blockSizeLong/1e9; val freeS=stat.availableBlocksLong*stat.blockSizeLong/1e9
    tvStorage.text="Penyimpanan: %.1f GB terpakai / %.1f GB total | Bebas %.1f GB".format(totalS-freeS,totalS,freeS)
    // 5. JARINGAN REAL
    val cm=getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val net=cm.activeNetwork; val cap=cm.getNetworkCapabilities(net)
    val type=when{ cap?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true->"Wi-Fi"; cap?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true->"Seluler"; else->"Tidak ada" }
    val down=cap?.linkDownstreamBandwidthKbps?:0; val up=cap?.linkUpstreamBandwidthKbps?:0
    tvJaringan.text="Jaringan: %s | Link Down %d Kbps / Up %d Kbps | Operator: %s".format(type,down,up,getOperator())
    tvTraffic.text="Traffic HP ini: Download %.2f MB | Upload %.2f MB (TrafficStats)".format(TrafficStats.getTotalRxBytes()/1e6, TrafficStats.getTotalTxBytes()/1e6)
    // 6. DEVICE REAL - bukan iPhone lagi!
    tvInfo.text="Device REAL:\n%s %s\nAndroid %s (API %d)\nBoard: %s | Hardware: %s\nRAM Total: %.2f GB\nIP Lokal: %s".format(Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.BOARD, Build.HARDWARE, totalGB, getLocalIp())
  }
  fun getOperator():String{ try{ val tm=getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager; return tm.networkOperatorName }catch(e:Exception){ return "-" } }
  fun getLocalIp():String{ try{ for(ni in NetworkInterface.getNetworkInterfaces()){ for(a in ni.inetAddresses){ if(!a.isLoopbackAddress && a.hostAddress?.contains(":")==false) return a.hostAddress?:"-" } } }catch(e:Exception){} ; return "-" }
  var lastIdle=0L; var lastTotal=0L
  fun readCpuLoad():Double{ try{ val line=File("/proc/stat").readLines().first{it.startsWith("cpu ")}.split("\\s+".toRegex()); val idle=line[4].toLong()+line[5].toLong(); val total=line.subList(1,line.size).sumOf{it.toLong()}; val dIdle=idle-lastIdle; val dTotal=total-lastTotal; lastIdle=idle; lastTotal=total; if(dTotal==0L) return 0.0; return (1.0-dIdle.toDouble()/dTotal)*100 }catch(e:Exception){ return 0.0 } }
}
