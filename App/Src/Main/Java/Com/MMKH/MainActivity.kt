package com.mmkh.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import 
androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import 
androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import 
java.util.concurrent.Executors

private val Navy = Color(0xFF0B1220)
private val Panel = Color(0xFF172338)
private val Blue = Color(0xFF2563EB)
private val worker = Executors.newSingleThreadExecutor()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        
super.onCreate(savedInstanceState)
        setContent { MMKHApp(this) }
    }
}

private class WallServer : NanoHTTPD(8080) {
    @Volatile var photo: ByteArray? = null
    @Volatile var rows: Int = 1
    @Volatile var cols: Int = 2

    override fun serve(session: IHTTPSession): Response {
        return when (session.uri) {
            "/info" -> {
                val data = JSONObject().put("rows", rows).put("cols", 
cols)
                    .put("ready", photo != null).toString()
                newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", data)
            }
            "/media" -> {
                val bytes = photo
                if (bytes == null) newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "No image selected")
                else newFixedLengthResponse(Response.Status.OK, "image/jpeg", bytes.inputStream(), 
bytes.size.toLong())
            }
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "MMKH")
        }
    }
}

@Composable
private fun MMKHApp(context: Context) {
    var role by remember { mutableStateOf("host") }
    var server by remember { mutableStateOf<WallServer?>(null) }
    var hostIp by remember { 
mutableStateOf("") }
    var rowText by remember { mutableStateOf("1") }
    var colText by remember { mutableStateOf("1") }
    var rows by remember { mutableIntStateOf(1) }
    var cols by remember { mutableIntStateOf(2) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var receiverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("برای شروع، عکس را انتخاب کنید.") }
    var fullscreen by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            worker.execute {
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null) {
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            selectedBitmap = bmp
                            val jpeg = 
ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
                            server?.photo = jpeg
                            status = "عکس انتخاب شد؛ برای اشتراک‌گذاری سرور را روشن کنید."
                        }
                    }
                } catch (e: Exception) { status = "خطا در خواندن عکس: ${e.message}" }
            }
        }
    }

    fun localIp(): String {
        return try {
            val wifi = 
context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            Formatter.formatIpAddress(wifi.connectionInfo.ipAddress)
        } catch (_: Exception) { "IP در دسترس نیست" }
    }

    if (fullscreen && receiverBitmap != null) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable { fullscreen = false }, contentAlignment = Alignment.Center) {
            
Image(receiverBitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        return
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue, background = Navy, surface = Panel)) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MMKH", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Text("MULTI-PHONE IMAGE WALL", color = Color(0xFF93C5FD), fontSize = 11.sp)
                    }
                    Text("MVP 0.2", color = Color(0xFF86EFAC), fontSize = 
12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = role == "host", onClick = { role = "host" }, label = { Text("گوشی اصلی") })
                    FilterChip(selected = role == "receiver", onClick = { role = "receiver" }, label = { Text("گوشی نمایشگر") })
                }

                if (role == "host") {
                    Text("۱. عکس را انتخاب کن", color = Color.White, fontWeight = 
FontWeight.Bold)
                    Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text("انتخاب عکس از گوشی") }

                    selectedBitmap?.let {
                        Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(150.dp), contentScale = ContentScale.Fit)
                    }

                    Text("۲. اندازه دیوار تصویری", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = 
Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("سطرها: $rows", color = Color.LightGray)
                            Slider(value = rows.toFloat(), onValueChange = { rows = it.toInt().coerceIn(1,4) }, valueRange = 1f..4f, steps = 2)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("ستون‌ها: $cols", color = Color.LightGray)
                            Slider(value = cols.toFloat(), onValueChange = { cols = it.toInt().coerceIn(1,4) }, 
valueRange = 1f..4f, steps = 2)
                        }
                    }
                    Text("تعداد نمایشگرها: ${rows * cols} (حداکثر ۱۶)", color = Color(0xFF93C5FD))

                    Button(
                        onClick = {
                            try {
                                val s = server ?: WallServer().also { server = it }
                                s.rows = rows
                                s.cols = cols
                                s.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
                                status = "سرور فعال است. IP گوشی اصلی: ${localIp()}  •  
پورت 8080"
                            } catch (e: Exception) { status = "خطا در روشن کردن سرور: ${e.message}" }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedBitmap != null
                    ) { Text("شروع اشتراک‌گذاری عکس") }

                    Text("IP گوشی اصلی: ${localIp()}:8080", color = Color(0xFFBFDBFE), fontSize = 13.sp)
                    Text("در گوشی‌های دیگر، همین IP را وارد کن. همه گوشی‌ها باید روی یک Wi-Fi یا Hotspot باشند.", color = 
Color.LightGray, fontSize = 12.sp)
                } else {
                    Text("اتصال به گوشی اصلی", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = hostIp, onValueChange = { hostIp = it },
                        label = { Text("IP گوشی اصلی، مثل 192.168.1.10") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Row(horizontalArrangement = 
Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rowText, onValueChange = { rowText = it.filter(Char::isDigit).take(1) },
                            label = { Text("شماره سطر") }, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
                        )
                        OutlinedTextField(
                            value = colText, onValueChange = { colText = it.filter(Char::isDigit).take(1) },
                            label = { Text("شماره ستون") }, modifier = 
Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
                        )
                    }
                    Button(onClick = {
                        status = "در حال دریافت عکس..."
                        worker.execute {
                            try {
                                val base = "http://${hostIp.trim().removePrefix("http://").removeSuffix("/")}:8080"
                                val infoConn = (URL("$base/info").openConnection() as HttpURLConnection).apply { connectTimeout = 5000; 
readTimeout = 5000 }
                                val info = infoConn.inputStream.bufferedReader().use { it.readText() }
                                val json = JSONObject(info)
                                val totalRows = json.getInt("rows")
                                val totalCols = json.getInt("cols")
                                val r = rowText.toIntOrNull() ?: 1
                                val c = colText.toIntOrNull() ?: 1
                                require(r in 1..totalRows && c in 1..totalCols) { "شماره سطر یا ستون خارج از محدوده است." }
                                val mediaConn = 
(URL("$base/media").openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 20000 }
                                val bytes = mediaConn.inputStream.use { it.readBytes() }
                                val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("فایل تصویر قابل خواندن نیست")
                                val tileW = original.width / totalCols
                                val tileH = original.height / totalRows
                                val left = (c - 1) * tileW
                                val top = (r - 1) * tileH
                                val width = if (c 
== totalCols) original.width - left else tileW
                                val height = if (r == totalRows) original.height - top else tileH
                                val tile = Bitmap.createBitmap(original, left, top, width, height)
                                receiverBitmap = tile
                                status = "متصل شدی: سطر $r، ستون $c از شبکه ${totalRows}×${totalCols}"
                            } catch (e: Exception) { status = "اتصال ناموفق: ${e.message}" }
                        }
                    }, modifier = 
Modifier.fillMaxWidth()) { Text("اتصال و دریافت قسمت تصویر") }

                    receiverBitmap?.let {
                        Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().weight(1f).clickable { fullscreen = true }, contentScale = ContentScale.Fit)
                        Button(onClick = { fullscreen = true }, modifier = Modifier.fillMaxWidth()) { Text("نمایش تمام‌صفحه") }
                    }
                }

                Text(status, color = Color(0xFFCBD5E1), fontSize = 
12.sp)
                Spacer(Modifier.height(2.dp))
                Text("نکته: این نسخه MVP فقط تقسیم عکس روی شبکه محلی را اجرا می‌کند؛ ویدئو، QR و تشخیص خودکار در نسخه‌های بعد اضافه می‌شوند.", color = Color.Gray, fontSize = 10.sp)
            }
        }
    }
}
