package com.example.kocumyanimda

import androidx.compose.foundation.layout.fillMaxWidth
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.height
import coil3.compose.AsyncImage
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.kocumyanimda.ui.theme.KocumYanımdaTheme
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KocumYanımdaTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Greeting(
                        name = "Koçum yanımda",
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
enum class Ekran { KARSILAMA, GIRIS, KAYIT, ANA,PROFIL, SIPARISLER, SEPET}
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    val auth = remember { FirebaseAuth.getInstance() }
    var yoneticiMi by remember { mutableStateOf(false) }
    var ekran by rememberSaveable { mutableStateOf(Ekran.KARSILAMA) }
    var oturumKontrolEdiliyor by remember { mutableStateOf(true) }
    val context = LocalContext.current
    var kontrolHatasi by remember { mutableStateOf(false) }
    var denemeSayisi by remember { mutableStateOf(0) }

    DisposableEffect(denemeSayisi) {
        val uid = auth.currentUser?.uid
        var ekranAcik = true

        if (uid == null) {
            ekran = Ekran.KARSILAMA
            oturumKontrolEdiliyor = false
        } else {
            uyelikDurumunuGetir(uid).addOnCompleteListener { durum ->
                if (ekranAcik) {
                    when {
                        !durum.isSuccessful -> {
                            kontrolHatasi = true
                        }
                        durum.result.aktif  -> {
                            yoneticiMi =durum.result.yonetici
                            if (ekran !in listOf(Ekran.PROFIL, Ekran.SIPARISLER, Ekran.SEPET)) {
                                ekran = Ekran.ANA
                            }
                        }
                        else -> {
                            auth.signOut()
                            ekran = Ekran.KARSILAMA
                            Toast.makeText(context, "Bu hesap pasif durumda.", Toast.LENGTH_LONG).show()
                        }
                    }
                    oturumKontrolEdiliyor = false
                }
            }
        }

        onDispose { ekranAcik = false }
    }

    if (kontrolHatasi) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Üyelik durumu kontrol edilemedi.")

            Button(onClick = {
                kontrolHatasi = false
                oturumKontrolEdiliyor = true
                denemeSayisi++
            }) {
                Text("Tekrar dene")
            }
        }
        return
    }
    BackHandler(enabled = ekran == Ekran.GIRIS || ekran == Ekran.KAYIT) {
        ekran = Ekran.KARSILAMA
    }
    BackHandler(enabled = ekran in listOf(Ekran.PROFIL, Ekran.SIPARISLER, Ekran.SEPET)) {
        ekran = Ekran.ANA
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (ekran == Ekran.ANA) {
            if (yoneticiMi){
                Text(
                    text = "yönetici paneli",
                    style = MaterialTheme.typography.headlineMedium
                )
                PaketEkle()
                KullaniciListesi()
                var siparisler by remember { mutableStateOf(emptyList<Pair<String, List<String>>>()) }
                var mesaj by remember { mutableStateOf("Siparişler yükleniyor…") }
                var secilenSiparis by remember { mutableStateOf<String?>(null) }

                DisposableEffect(Unit) {
                    val dinleyici = FirebaseFirestore.getInstance().collection("siparisler").whereEqualTo("durum", "beklemede").addSnapshotListener { sonuc, hata ->
                            if (sonuc != null && hata == null) {
                                siparisler = sonuc.documents.map { belge ->
                                    val paketler = belge.get("paketIdleri") as? List<*>
                                    belge.id to paketler?.filterIsInstance<String>().orEmpty()
                                }
                                mesaj = "Bekleyen sipariş: ${siparisler.size}"
                            } else {
                                siparisler = emptyList()
                                mesaj = "Siparişler okunamadı: ${hata?.localizedMessage.orEmpty()}"
                            }
                        }

                    onDispose { dinleyici.remove() }
                }

                Text(mesaj)

                siparisler.forEach { (id, paketIdleri) ->
                    Text("Sipariş ${id.takeLast(6)} · ${paketIdleri.size} paket")

                    TextButton(onClick = { secilenSiparis = id }) {
                        Text("İncele")
                    }
                }

                secilenSiparis?.let { id ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { secilenSiparis = null },
                        title = { Text("Sipariş detayları") },
                        text = {
                            val paketIdleri = siparisler.firstOrNull { it.first == id }?.second.orEmpty()

                            Column(
                                modifier = Modifier.verticalScroll(
                                    androidx.compose.foundation.rememberScrollState()
                                )
                            ) {
                                Text("Sipariş numarası\n$id")
                                Text("Hizmetler", style = MaterialTheme.typography.titleMedium)

                                paketIdleri.forEach { paketId ->
                                    var paketAdi by remember(paketId) { mutableStateOf("Yükleniyor…") }

                                    DisposableEffect(paketId) {
                                        val dinleyici = FirebaseFirestore.getInstance().collection("paketler").document(paketId).addSnapshotListener { belge, hata ->
                                                paketAdi = when {
                                                    hata != null -> "Paket okunamadı"
                                                    else -> belge?.getString("ad") ?: "Paket bulunamadı"
                                                }
                                            }
                                        onDispose { dinleyici.remove() }
                                    }

                                    Text("• $paketAdi")
                                }
                            }
                        },
                        confirmButton = {
                            SiparisOnayla(id) { secilenSiparis = null }
                        },
                        dismissButton = {
                            TextButton(onClick = { secilenSiparis = null }) {
                                Text("Kapat")
                            }
                        }
                    )
                }
            }
            TextButton(onClick = { ekran = Ekran.SEPET }) {Text("Sepeti aç")}
            TextButton(onClick = { ekran = Ekran.SIPARISLER }) {
                Text(if (yoneticiMi) "Tüm siparişler" else "Siparişlerim")
            }
            AnaEkran(
                isim = auth.currentUser?.displayName,
                yoneticiMi = yoneticiMi,
                profilAc = {ekran= Ekran.PROFIL},
                cikisYap = {
                    auth.signOut()
                    ekran = Ekran.KARSILAMA
                }
            )
        }
        else if (ekran == Ekran.SEPET) {
            Text("Sepetim", style = MaterialTheme.typography.headlineMedium)

            androidx.compose.foundation.layout.Box(
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                HizmetListesi(yoneticiMi, sepetGoster = true)
            }

            TextButton(onClick = { ekran = Ekran.ANA }) {
                Text("Ana ekrana dön")
            }
        }
        else if (ekran == Ekran.SIPARISLER) {
            Siparislerim(yoneticiMi)

            TextButton(onClick = { ekran = Ekran.ANA }) {
                Text("Ana ekrana dön")
            }
        }
         else if (ekran == Ekran.PROFIL) {
            val kullanici = auth.currentUser

            Text("Profilim", style = MaterialTheme.typography.headlineMedium)
            var yeniIsim by remember(kullanici?.uid) {
                mutableStateOf(kullanici?.displayName.orEmpty())
            }
            var kaydediliyor by remember { mutableStateOf(false) }
            var profilMesaji by remember { mutableStateOf("") }

            OutlinedTextField(
                value = yeniIsim,
                onValueChange = {
                    yeniIsim = it
                    profilMesaji = ""
                },
                label = { Text("Ad Soyad") },
                singleLine = true,
                enabled = !kaydediliyor
            )

            Button(
                enabled = kullanici != null &&
                        !kaydediliyor &&
                        yeniIsim.isNotBlank() &&
                        yeniIsim.trim() != kullanici.displayName.orEmpty(),
                onClick = {
                    if (kullanici != null) {
                        val isim = yeniIsim.trim()
                        val guncelleme = userProfileChangeRequest {
                            displayName = isim
                        }

                        kaydediliyor = true
                        profilMesaji = ""

                        kullanici.updateProfile(guncelleme)
                            .addOnCompleteListener { sonuc ->
                                kaydediliyor = false
                                profilMesaji = if (sonuc.isSuccessful) {
                                    yeniIsim = isim
                                    "Adın ve soyadın güncellendi."
                                } else {
                                    "Kaydedilemedi. Tekrar deneyebilirsin."
                                }
                            }
                    }
                }
            ) {
                Text(if (kaydediliyor) "Kaydediliyor…" else "Kaydet")
            }

            if (profilMesaji.isNotEmpty()) {
                Text(profilMesaji)
            }
            Text("E-posta: ${kullanici?.email.orEmpty()}")
            var yeniEposta by remember(kullanici?.uid) {mutableStateOf("") }
            val epostaGecerli = android.util.Patterns.EMAIL_ADDRESS.matcher(yeniEposta.trim()).matches()

            OutlinedTextField(
                value = yeniEposta,
                onValueChange = {yeniEposta = it},
                label = {Text("yeni e-posta adresi")},
                singleLine = true,
                isError = yeniEposta.isNotBlank() && !epostaGecerli
            )

            var baglantiGonderiliyor by remember { mutableStateOf(false) }
            var epostaMesaji by remember { mutableStateOf("") }

            val adres = yeniEposta.trim()

            Button(
                enabled = kullanici != null && epostaGecerli &&
                        !adres.equals(kullanici.email, ignoreCase = true) &&
                        !baglantiGonderiliyor,
                onClick = {
                    if (kullanici != null) {
                        baglantiGonderiliyor = true
                        epostaMesaji = ""

                        kullanici.verifyBeforeUpdateEmail(adres)
                            .addOnCompleteListener { sonuc ->
                                baglantiGonderiliyor = false
                                epostaMesaji = when {
                                    sonuc.isSuccessful ->
                                        "Doğrulama bağlantısı $adres adresine gönderildi."

                                    sonuc.exception is com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException ->
                                        "Çıkış yapıp tekrar giriş yaptıktan sonra yeniden dene."

                                    else ->
                                        "Bağlantı gönderilemedi. Adresi kontrol edip tekrar dene."
                                }
                            }
                    }
                }
            ) {
                Text(if (baglantiGonderiliyor) "Gönderiliyor…" else "Doğrulama bağlantısı gönder")
            }

            if (epostaMesaji.isNotEmpty()) {
                Text(epostaMesaji)
            }
            var onayGoster by remember { mutableStateOf(false) }
            var pasiflestiriliyor by remember { mutableStateOf(false) }

            Button(
                enabled = kullanici != null && !pasiflestiriliyor,
                onClick = { onayGoster = true }
            ) {
                Text("Üyeliğimi pasifleştir")
            }

            if (onayGoster) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {
                        if (!pasiflestiriliyor) onayGoster = false
                    },
                    title = { Text("Üyeliğin pasifleştirilsin mi?") },
                    text = {
                        Text("Oturumun kapanacak. Hesabın pasif olduğu sürece giriş yapamayacaksın.")
                    },
                    confirmButton = {
                        TextButton(
                            enabled = kullanici != null && !pasiflestiriliyor,
                            onClick = {
                                if (kullanici != null) {
                                    pasiflestiriliyor = true
                                    val db = FirebaseFirestore.getInstance()
                                    val belge = db.collection("kullanicilar").document(kullanici.uid)

                                    db.runTransaction { islem ->
                                        islem.update(belge, "aktif", false)
                                        true
                                    }.addOnCompleteListener { sonuc ->
                                        pasiflestiriliyor = false
                                        onayGoster = false

                                        if (sonuc.isSuccessful) {
                                            auth.signOut()
                                            ekran = Ekran.KARSILAMA
                                            Toast.makeText(context, "Üyeliğin pasifleştirildi.", Toast.LENGTH_LONG).show()
                                        } else {
                                            profilMesaji = "Üyelik pasifleştirilemedi. Bağlantını kontrol edip tekrar dene."
                                        }
                                    }
                                }
                            }
                        ) {
                            Text(if (pasiflestiriliyor) "Kaydediliyor…" else "Evet, pasifleştir")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !pasiflestiriliyor,
                            onClick = { onayGoster = false }
                        ) {
                            Text("Vazgeç")
                        }
                    }
                )
            }
            TextButton(onClick = { ekran = Ekran.ANA }) {
                Text("Ana ekrana dön")
            }
        } else if (ekran != Ekran.KARSILAMA) {
            val kayitMi = ekran == Ekran.KAYIT
            val baslik = if (kayitMi) "Kayıt Ol" else "Giriş Yap"
            var adSoyad by rememberSaveable { mutableStateOf("") }
            var eposta by rememberSaveable { mutableStateOf("") }
            var sifre by remember { mutableStateOf("") }
            var kontrolBasladi by remember { mutableStateOf(false) }
            var kayitMesaji by remember { mutableStateOf("") }
            val epostaHatali = !android.util.Patterns.EMAIL_ADDRESS.matcher(eposta.trim()).matches()
            val sifreBos = sifre.isBlank()

            Text(
                text = "Giriş Yap",
                style = MaterialTheme.typography.headlineMedium
            )
            if (kayitMi) {
                OutlinedTextField(
                    value = adSoyad,
                    onValueChange = { adSoyad = it },
                    label = { Text("Ad Soyad") },
                    isError = kontrolBasladi && adSoyad.isBlank(),
                    singleLine = true
                )
            }
            OutlinedTextField(
                value = eposta,
                isError = kontrolBasladi && epostaHatali,
                onValueChange = { eposta = it },
                label = { Text("E-posta") },
                singleLine = true
            )

            OutlinedTextField(
                value = sifre,
                isError = kontrolBasladi && sifreBos,
                onValueChange = { sifre = it },
                label = { Text("Şifre") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )


            var kayitSuruyor by remember { mutableStateOf(false) }

            Button(
                enabled = !kayitSuruyor,
                onClick = {
                    kontrolBasladi = true
                    kayitMesaji = ""

                    val formGecerli = !epostaHatali && !sifreBos && (!kayitMi || adSoyad.isNotBlank())

                    if(formGecerli){
                        kayitSuruyor = true
                        val profilBilgisi = userProfileChangeRequest {
                            displayName = adSoyad.trim()
                        }

                        val istek = if(kayitMi){
                            auth.createUserWithEmailAndPassword(eposta.trim(),sifre)
                        }else {
                            auth.signInWithEmailAndPassword(eposta.trim(), sifre)
                        }
                        istek.addOnCompleteListener { sonuc ->
                            if (sonuc.isSuccessful && kayitMi) {
                                val kullanici = sonuc.result.user

                                if (kullanici != null) {
                                    kullanici.updateProfile(profilBilgisi)
                                        .addOnCompleteListener { profilSonucu ->
                                            kayitSuruyor = false
                                            kayitMesaji = if (profilSonucu.isSuccessful) {
                                                "Hesabın oluşturuldu. Adın ve soyadın kaydedildi."
                                            } else {
                                                "Hesabın oluşturuldu ancak adın ve soyadın kaydedilemedi."
                                            }
                                        }
                                } else {
                                    kayitSuruyor = false
                                    kayitMesaji = "Hesabın oluşturuldu ancak kullanıcı profiline erişilemedi."
                                }
                            } else if (!sonuc.isSuccessful) {
                                kayitSuruyor = false
                                kayitMesaji = if (kayitMi) {
                                    sonuc.exception?.localizedMessage ?: "Kayıt tamamlanamadı."
                                } else {
                                    "Giriş yapılamadı. E-posta ve şifreni kontrol edip tekrar dene."
                                }
                            } else {
                                val uid = sonuc.result.user?.uid

                                if (uid == null) {
                                    auth.signOut()
                                    kayitSuruyor = false
                                    kayitMesaji = "Kullanıcı bilgisine erişilemedi. Tekrar giriş yap."
                                } else {
                                    uyelikDurumunuGetir(uid).addOnCompleteListener { durum ->
                                        kayitSuruyor = false

                                        if (durum.isSuccessful && durum.result.aktif) {
                                            yoneticiMi = durum.result.yonetici
                                            kayitMesaji = ""
                                            ekran = Ekran.ANA
                                        } else {
                                            auth.signOut()
                                            kayitMesaji = if (durum.isSuccessful) {
                                                "Bu hesap pasif durumda."
                                            } else {
                                                "Üyelik durumu kontrol edilemedi. Tekrar dene."
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) {
                Text(if (kayitSuruyor) "Kaydediliyor…" else baslik)
            }

            if (kontrolBasladi) {
                val mesaj = when {
                    kayitMi && adSoyad.isBlank() -> "Adını ve soyadını yaz."
                    epostaHatali -> "Geçerli bir e-posta adresi yaz."
                    sifreBos -> "Şifreni gir."
                    else -> "Form hazır."
                }

                Text(mesaj)
            }
            if (kayitMesaji.isNotEmpty()) {
                Text(kayitMesaji)
            }
            if (!kayitMi){
                TextButton(
                    enabled = !kayitSuruyor,
                    onClick = {
                        if(epostaHatali){
                            kayitMesaji ="önce e-posta kutusuna geçerli bir adres yaz."
                        }else{
                            kayitSuruyor = true
                            kayitMesaji = ""

                            auth.sendPasswordResetEmail(eposta.trim())
                                .addOnCompleteListener {
                                    sonuc -> kayitSuruyor = false
                                    kayitMesaji = if(sonuc.isSuccessful){
                                        "bu adresle kayıtlı bir e-posta adresi varsa sıfırlama bağlantısı gönderildi."
                                    }else{
                                        "istek gönderilemedi. Biraz sonra tekrar dene."
                                    }
                                }
                        }
                    }
                ) {
                    Text("şifremi unuttum")
                }
            }
            TextButton(onClick = { ekran = Ekran.KARSILAMA }) {
                Text("Geri dön")
            }
        } else {
            TextButton(onClick = { ekran = Ekran.KAYIT }) {
                Text("Kayıt Ol")
            }
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium
            )
            Text("Hedeflerine birlikte ulaşalım.")

            Button(onClick = { ekran = Ekran.GIRIS }) {
                Text("Giriş Yap")
            }
        }
    }
}
@Composable
fun AnaEkran(yoneticiMi: Boolean, isim: String?, profilAc: () -> Unit, cikisYap: () -> Unit) {
    HizmetListesi(yoneticiMi)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isim.isNullOrBlank())"Hoş geldin" else "Hoş geldin, $isim",
            style = MaterialTheme.typography.headlineMedium
        )
        Button(onClick = profilAc) {Text("profilim") }
        Button(onClick = cikisYap) {
            Text("çıkış yap")
        }
    }
}
private data class UyelikDurumu(
    val aktif: Boolean,
    val yonetici: Boolean
)

private fun uyelikDurumunuGetir(uid: String): Task<UyelikDurumu> {
    val db = FirebaseFirestore.getInstance()
    val belge = db.collection("kullanicilar").document(uid)

    return db.runTransaction {
        islem -> val kayit = islem.get(belge)

        if (kayit.exists()) {
            UyelikDurumu(
                aktif = kayit.getBoolean("aktif") == true,
                yonetici = kayit.getString("rol") == "admin"
            )
        } else {
            islem.set(belge, mapOf("aktif" to true))
            UyelikDurumu(aktif = true, yonetici = false)
        }
    }
}
@Composable
private fun PaketEkle(hizmet: HizmetOzeti?= null){
    var formAcik by rememberSaveable {mutableStateOf(false)}
    var ad by rememberSaveable {mutableStateOf("")}
    var aciklama by rememberSaveable {mutableStateOf("")}
    var fotografUrl by rememberSaveable { mutableStateOf("") }
    var fiyat by rememberSaveable{mutableStateOf("") }
    var kontenjan by rememberSaveable {mutableStateOf("") }
    var kaydediliyor by rememberSaveable {mutableStateOf(false) }
    var mesaj by rememberSaveable {mutableStateOf("")}
    val context = LocalContext.current

    Button(onClick = {
        ad = hizmet?.ad.orEmpty()
        aciklama = hizmet?.aciklama.orEmpty()
        fotografUrl = hizmet?.fotografUrl.orEmpty()
        fiyat = hizmet?.let {
            java.math.BigDecimal.valueOf(it.fiyatKurus, 2).toPlainString()
        }.orEmpty()
        kontenjan = hizmet?.kontenjan?.toString().orEmpty()
        mesaj = ""
        formAcik = true
    }) {
        Text(if (hizmet == null) "Paket ekle" else "Düzenle")
    }
    if (!formAcik) return

    androidx.compose.material3.AlertDialog(
        onDismissRequest = {
            if (!kaydediliyor) formAcik = false
        },
        title = { Text(if (hizmet == null) "Yeni hizmet paketi" else "Paketi düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(
                    androidx.compose.foundation.rememberScrollState()
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ad,
                    onValueChange = { ad = it },
                    label = { Text("Hizmet adı") },
                    singleLine = true,
                    enabled = !kaydediliyor
                )
                OutlinedTextField(
                    value = aciklama,
                    onValueChange = { aciklama = it },
                    label = { Text("Açıklama") },
                    enabled = !kaydediliyor
                )
                OutlinedTextField(
                    value = fotografUrl,
                    onValueChange = { fotografUrl = it },
                    label = { Text("Fotoğraf adresi (isteğe bağlı)") },
                    singleLine = true,
                    enabled = !kaydediliyor
                )
                OutlinedTextField(
                    value = fiyat,
                    onValueChange = { fiyat = it },
                    label = { Text("Fiyat (TL)") },
                    singleLine = true,
                    enabled = !kaydediliyor
                )
                OutlinedTextField(
                    value = kontenjan,
                    onValueChange = { kontenjan = it },
                    label = { Text("Kontenjan") },
                    singleLine = true,
                    enabled = !kaydediliyor
                )
                if (mesaj.isNotEmpty()) Text(mesaj)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !kaydediliyor,
                onClick = {
                    val tutar = fiyat.trim().replace(',', '.').toBigDecimalOrNull()
                    val adet = kontenjan.trim().toIntOrNull()
                    val kurus = try {
                        tutar?.movePointRight(2)?.longValueExact()
                    } catch (_: ArithmeticException) {
                        null
                    }

                    when {
                        ad.isBlank() || aciklama.isBlank() ->
                            mesaj = "Hizmet adını ve açıklamasını yaz."

                        kurus == null || kurus <= 0 ->
                            mesaj = "Geçerli bir fiyat yaz. Örneğin 750 veya 750,50."

                        adet == null || adet <= 0 ->
                            mesaj = "Kontenjan için sıfırdan büyük bir tam sayı yaz."

                        else -> {
                            kaydediliyor = true
                            mesaj = ""

                            val paket = mapOf(
                                "ad" to ad.trim(),
                                "aciklama" to aciklama.trim(),
                                "fotografUrl" to fotografUrl.trim(),
                                "fiyatKurus" to kurus,
                                "kontenjan" to adet,
                                "satista" to true
                            )

                            val paketler = FirebaseFirestore.getInstance().collection("paketler")

                            val istek = if (hizmet == null) {
                                paketler.add(paket)
                            } else {
                                paketler.document(hizmet.id).update(
                                    mapOf(
                                        "ad" to ad.trim(),
                                        "aciklama" to aciklama.trim(),
                                        "fotografUrl" to fotografUrl.trim(),
                                        "fiyatKurus" to kurus,
                                        "kontenjan" to adet
                                    )
                                )
                            }

                            istek.addOnCompleteListener { sonuc ->
                                    kaydediliyor = false
                                    if (sonuc.isSuccessful) {
                                        formAcik = false
                                        ad = ""
                                        aciklama = ""
                                        fiyat = ""
                                        kontenjan = ""
                                        Toast.makeText(context, "Paket kaydedildi.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        mesaj = "Paket kaydedilemedi: ${sonuc.exception?.localizedMessage.orEmpty()}"
                                    }
                                }
                        }
                    }
                }
            ) {
                Text(if (kaydediliyor) "Kaydediliyor…" else "Kaydet")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !kaydediliyor,
                onClick = { formAcik = false }
            ) {
                Text("Vazgeç")
            }
        }
    )

}
private data class HizmetOzeti(
    val id: String,
    val ad: String,
    val fiyatKurus: Long,
    val kontenjan: Long,
    val aciklama: String,
    val satista: Boolean,
    val fotografUrl: String = ""
)

@Composable
private fun HizmetListesi(yoneticiMi: Boolean, sepetGoster: Boolean = false) {
    var seciliPaketId by rememberSaveable { mutableStateOf<String?>(null) }
    var hizmetler by remember { mutableStateOf(emptyList<HizmetOzeti>()) }
    var yukleniyor by remember { mutableStateOf(true) }
    var hata by remember { mutableStateOf(false) }

    DisposableEffect(yoneticiMi) {
        val paketler = FirebaseFirestore.getInstance().collection("paketler")

        val sorgu = if (yoneticiMi) {
            paketler
        } else {
            paketler.whereEqualTo("satista", true)
        }

        val dinleyici = sorgu.addSnapshotListener { sonuc, sorun ->
                yukleniyor = false
                hata = sorun != null

                if (sorun == null && sonuc != null) {
                    hizmetler = sonuc.documents.mapNotNull { belge ->
                        val ad = belge.getString("ad") ?: return@mapNotNull null
                        val fiyat = belge.getLong("fiyatKurus") ?: return@mapNotNull null
                        val kontenjan = belge.getLong("kontenjan") ?: return@mapNotNull null

                        HizmetOzeti(id = belge.id, ad = ad, fiyatKurus = fiyat, kontenjan = kontenjan, aciklama = belge.getString("aciklama").orEmpty(), satista = belge.getBoolean("satista") == true,fotografUrl = belge.getString("fotografUrl").orEmpty())
                    }
                }
            }

        onDispose { dinleyici.remove() }
    }
    if (sepetGoster) {
        when {
            yukleniyor -> Text("Paketler yükleniyor…")
            hata -> Text("Paketler okunamadı. Geri dönüp tekrar dene.")
            else -> Sepetim(hizmetler)
        }
        return
    }
    val seciliPaket = hizmetler.firstOrNull { it.id == seciliPaketId }

    if (seciliPaket != null && !hata) {
        val fiyatTL = java.math.BigDecimal.valueOf(seciliPaket.fiyatKurus, 2)
        val fiyatYazisi = java.text.NumberFormat
            .getCurrencyInstance(java.util.Locale.forLanguageTag("tr-TR"))
            .format(fiyatTL)

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { seciliPaketId = null },
            title = { Text(seciliPaket.ad) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (seciliPaket.fotografUrl.isNotBlank()) {
                        AsyncImage(
                            model = seciliPaket.fotografUrl,
                            contentDescription = "${seciliPaket.ad} fotoğrafı",
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }
                    Text(seciliPaket.aciklama.ifBlank { "Açıklama eklenmemiş." })
                    Text("Fiyat: $fiyatYazisi")
                    Text("Kalan kontenjan: ${seciliPaket.kontenjan}")
                    SepeteEkle(seciliPaket)
                }
            },
            confirmButton = {
                TextButton(onClick = { seciliPaketId = null }) {
                    Text("Kapat")
                }
            }
        )
    }
    Text("Hizmetler", style = MaterialTheme.typography.titleLarge)

    when {
        yukleniyor -> Text("Hizmetler yükleniyor…")
        hata -> Text("Hizmetler alınamadı.")
        hizmetler.isEmpty() -> Text("Şu anda satışta hizmet yok.")
        else -> {
            val paraBicimi = remember {
                java.text.NumberFormat.getCurrencyInstance(java.util.Locale("tr", "TR"))
            }

            androidx.compose.foundation.lazy.LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    count = hizmetler.size,
                    key = { index -> hizmetler[index].id }
                ) { index ->
                    val hizmet = hizmetler[index]
                    val fiyatTL = java.math.BigDecimal.valueOf(hizmet.fiyatKurus, 2)

                    Column {
                        Text(hizmet.ad, style = MaterialTheme.typography.titleMedium)
                        Text("${paraBicimi.format(fiyatTL)} · Kontenjan: ${hizmet.kontenjan}")
                        TextButton(onClick = { seciliPaketId = hizmet.id }) {
                            Text("Detayı gör")
                        }
                        if (yoneticiMi) {
                            PaketEkle(hizmet)
                            PaketSil(hizmet)
                            SatisDurumu(hizmet)
                        }
                    }
                }
            }
        }
    }
}@Composable
private fun PaketSil(hizmet: HizmetOzeti) {
    var onayAcik by rememberSaveable { mutableStateOf(false) }
    var siliniyor by remember { mutableStateOf(false) }
    val context = LocalContext.current

    TextButton(onClick = { onayAcik = true }) {
        Text("Sil")
    }

    if (!onayAcik) return

    androidx.compose.material3.AlertDialog(
        onDismissRequest = {
            if (!siliniyor) onayAcik = false
        },
        title = { Text("Paket silinsin mi?") },
        text = { Text("“${hizmet.ad}” kalıcı olarak silinecek.") },
        confirmButton = {
            TextButton(
                enabled = !siliniyor,
                onClick = {
                    siliniyor = true

                    FirebaseFirestore.getInstance()
                        .collection("paketler")
                        .document(hizmet.id)
                        .delete()
                        .addOnCompleteListener { sonuc ->
                            siliniyor = false
                            onayAcik = false

                            val mesaj = if (sonuc.isSuccessful) {
                                "Paket silindi."
                            } else {
                                "Paket silinemedi. Tekrar dene."
                            }
                            Toast.makeText(context, mesaj, Toast.LENGTH_SHORT).show()
                        }
                }
            ) {
                Text(if (siliniyor) "Siliniyor…" else "Evet, sil")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !siliniyor,
                onClick = { onayAcik = false }
            ) {
                Text("Vazgeç")
            }
        }
    )
}
@Composable
private fun SatisDurumu(hizmet: HizmetOzeti) {
    var guncelleniyor by remember(hizmet.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val satisaAcilacak = !hizmet.satista

    Text(if (hizmet.satista) "Durum: Satışta" else "Durum: Satışa kapalı")

    TextButton(
        enabled = !guncelleniyor && (!satisaAcilacak || hizmet.kontenjan > 0),
        onClick = {
            guncelleniyor = true

            val db = FirebaseFirestore.getInstance()
            val belge = db.collection("paketler").document(hizmet.id)

            db.runTransaction { islem ->
                val kayit = islem.get(belge)

                if (satisaAcilacak) {
                    val kontenjan = kayit.getLong("kontenjan") ?: 0L
                    require(kontenjan > 0) { "Paketin kontenjanı dolu." }
                }

                islem.update(belge, "satista", satisaAcilacak)
            }.addOnCompleteListener { sonuc ->
                guncelleniyor = false

                val mesaj = when {
                    !sonuc.isSuccessful -> "Satış durumu güncellenemedi."
                    satisaAcilacak -> "Paket satışa açıldı."
                    else -> "Paket satıştan kaldırıldı."
                }
                Toast.makeText(context, mesaj, Toast.LENGTH_SHORT).show()
            }
        }
    ) {
        Text(if (satisaAcilacak) "Satışa aç" else "Satıştan kaldır")
    }
}
@Composable
private fun SepeteEkle(hizmet: HizmetOzeti) {
    var ekleniyor by remember(hizmet.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

    Button(
        enabled = !ekleniyor && hizmet.satista && hizmet.kontenjan > 0,
        onClick = {
            ekleniyor = true
            val db = FirebaseFirestore.getInstance()
            val belge = db.collection("kullanicilar").document(uid)
                .collection("sepet").document(hizmet.id)

            db.runTransaction { islem ->
                if (islem.get(belge).exists()) {
                    false
                } else {
                    islem.set(belge, mapOf("adet" to 1))
                    true
                }
            }.addOnCompleteListener { sonuc ->
                ekleniyor = false
                val mesaj = when {
                    !sonuc.isSuccessful -> "Paket sepete eklenemedi."
                    sonuc.result == true -> "Paket sepetine eklendi."
                    else -> "Bu paket zaten sepetinde."
                }
                Toast.makeText(context, mesaj, Toast.LENGTH_SHORT).show()
            }
        }
    ) {
        Text(if (ekleniyor) "Ekleniyor…" else "Sepete ekle")
    }
}
@Composable
private fun Sepetim(hizmetler: List<HizmetOzeti>) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val context = LocalContext.current
    val sepet = remember(uid) {
        FirebaseFirestore.getInstance()
            .collection("kullanicilar").document(uid)
            .collection("sepet")
    }
    var paketIdleri by remember(sepet) { mutableStateOf(emptyList<String>()) }
    var yukleniyor by remember(sepet) { mutableStateOf(true) }
    var hata by remember(sepet) { mutableStateOf(false) }

    DisposableEffect(sepet) {
        val dinleyici = sepet.addSnapshotListener { sonuc, sorun ->
            yukleniyor = false
            hata = sorun != null
            if (sonuc != null && sorun == null) {
                paketIdleri = sonuc.documents.map { it.id }
            }
        }
        onDispose { dinleyici.remove() }
    }

    val paketler = hizmetler.associateBy { it.id }
    val paraBicimi = remember {
        java.text.NumberFormat.getCurrencyInstance(
            java.util.Locale.forLanguageTag("tr-TR")
        )
    }


            Column(
                modifier = Modifier.verticalScroll(
                    androidx.compose.foundation.rememberScrollState()
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    yukleniyor -> Text("Sepet yükleniyor…")
                    hata -> Text("Sepet okunamadı. Kapatıp tekrar dene.")
                    else -> {
                        var toplam = java.math.BigDecimal.ZERO

                        if (paketIdleri.isEmpty()) Text("Sepetin boş.")

                        for (id in paketIdleri) {
                            val hizmet = paketler[id]

                            if (hizmet != null && hizmet.satista && hizmet.kontenjan > 0) {
                                val fiyat = java.math.BigDecimal.valueOf(hizmet.fiyatKurus, 2)
                                toplam = toplam.add(fiyat)
                                Text("${hizmet.ad} · ${paraBicimi.format(fiyat)}")
                            } else {
                                Text("${hizmet?.ad ?: "Bu paket"} şu anda alınamıyor.")
                            }

                            TextButton(onClick = {
                                sepet.document(id).delete()
                                    .addOnFailureListener {
                                        Toast.makeText(
                                            context,
                                            "Paket sepetten çıkarılamadı.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            }) {
                                Text("Sepetten çıkar")
                            }
                        }

                        Text(
                            "Toplam: ${paraBicimi.format(toplam)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (toplam.signum() > 0) {
                            AvroKarsiligi(toplam)
                        }
                        SiparisVer(uid, paketIdleri, paketler)
                    }
                }
            }
    }
@Composable
private fun SiparisVer(
    uid: String,
    paketIdleri: List<String>,
    paketler: Map<String, HizmetOzeti>
) {
    val context = LocalContext.current
    var gonderiliyor by remember(uid) { mutableStateOf(false) }

    val sepetUygun = paketIdleri.isNotEmpty() && paketIdleri.all { id ->
        val paket = paketler[id]
        paket != null && paket.satista && paket.kontenjan > 0
    }

    Button(
        enabled = sepetUygun && !gonderiliyor,
        onClick = {
            gonderiliyor = true

            val db = FirebaseFirestore.getInstance()
            val sepet = db.collection("kullanicilar").document(uid)
                .collection("sepet")
            val siparis = db.collection("siparisler").document()
            val secilenIdler = paketIdleri.toList()

            db.runTransaction { islem ->
                // Önce sepetteki kayıtları ve paketlerin son durumunu oku.
                for (id in secilenIdler) {
                    val sepetKaydi = islem.get(sepet.document(id))
                    val paketKaydi = islem.get(db.collection("paketler").document(id))

                    check(sepetKaydi.getLong("adet") == 1L) {
                        "Sepet değişti."
                    }
                    check(
                        paketKaydi.getBoolean("satista") == true &&
                                (paketKaydi.getLong("kontenjan") ?: 0L) > 0L &&
                                paketKaydi.getLong("fiyatKurus") == paketler[id]?.fiyatKurus
                    ) {
                        "Paketin fiyatı veya satış durumu değişti."
                    }
                }

                // Kontroller geçince siparişi oluştur ve ilgili sepet kayıtlarını sil.
                islem.set(
                    siparis,
                    mapOf(
                        "kullaniciId" to uid,
                        "paketIdleri" to secilenIdler,
                        "durum" to "beklemede",
                        "olusturulma" to
                                com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
                for (id in secilenIdler) {
                    islem.delete(sepet.document(id))
                }
                true
            }.addOnCompleteListener { sonuc ->
                gonderiliyor = false
                val mesaj = if (sonuc.isSuccessful) {
                    "Siparişin alındı. Yönetici onayı bekleniyor."
                } else {
                    "Sipariş oluşturulamadı. Sepeti ve bağlantını kontrol et."
                }
                Toast.makeText(context, mesaj, Toast.LENGTH_LONG).show()
            }
        }
    ) {
        Text(if (gonderiliyor) "Gönderiliyor…" else "Sipariş ver")
    }
}
@Composable
private fun SiparisOnayla(id: String, onaylandi: () -> Unit) {
    var isleniyor by remember(id) { mutableStateOf(false) }
    var hata by remember(id) { mutableStateOf("") }

    Button(
        enabled = !isleniyor,
        onClick = {
            isleniyor = true
            hata = ""

            val db = FirebaseFirestore.getInstance()
            val siparisRef = db.collection("siparisler").document(id)

            db.runTransaction { islem ->
                val siparis = islem.get(siparisRef)
                check(siparis.getString("durum") == "beklemede") {
                    "Bu sipariş artık beklemede değil."
                }

                val paketIdleri = siparis.get("paketIdleri") as? List<*>
                check(!paketIdleri.isNullOrEmpty()) {
                    "Siparişte paket bulunamadı."
                }

                val paketler = paketIdleri.map { paketId ->
                    check(paketId is String && paketId.isNotBlank()) {
                        "Siparişteki paket bilgisi eksik."
                    }
                    val ref = db.collection("paketler").document(paketId)
                    val paket = islem.get(ref)
                    val kontenjan = paket.getLong("kontenjan") ?: 0L
                    check(paket.getBoolean("satista") == true && kontenjan > 0) {
                        "Paket satışa kapalı veya kontenjanı dolu."
                    }
                    ref to kontenjan
                }

                for ((ref, kontenjan) in paketler) {
                    islem.update(ref, "kontenjan", kontenjan - 1)
                }
                islem.update(siparisRef, "durum", "onaylandi")
                true
            }.addOnSuccessListener {
                onaylandi()
            }.addOnFailureListener { sorun ->
                isleniyor = false
                hata = sorun.localizedMessage ?: "Sipariş onaylanamadı."
            }
        }
    ) {
        Text(if (isleniyor) "Onaylanıyor…" else "Onayla")
    }

    if (hata.isNotEmpty()) Text(hata)
}
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Siparislerim(
    yoneticiMi: Boolean
) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val baslik = if (yoneticiMi) "Tüm siparişler" else "Siparişlerim"
    var onayliSiparisVar by remember(uid) { mutableStateOf(false) }

    var satirlar by remember(uid) { mutableStateOf(emptyList<Pair<String, String>>()) }
    var mesaj by remember(uid) { mutableStateOf("Siparişler yükleniyor…") }

    DisposableEffect(uid, yoneticiMi) {
        val siparisler = FirebaseFirestore.getInstance().collection("siparisler")
        val sorgu = if (yoneticiMi) {
            siparisler
        } else {
            siparisler.whereEqualTo("kullaniciId", uid)
        }

        val dinleyici = sorgu.addSnapshotListener { sonuc, hata ->
            onayliSiparisVar = hata == null &&
                    sonuc?.documents?.any { it.getString("durum") == "onaylandi" } == true
            if (hata != null || sonuc == null) {
                satirlar = emptyList()
                mesaj = "Siparişler okunamadı: ${hata?.localizedMessage.orEmpty()}"
            } else {
                satirlar = sonuc.documents.map { belge ->
                    belge.id to belge.getString("durum").orEmpty()
                }
                mesaj = if (satirlar.isEmpty()) "Gösterilecek sipariş yok." else ""
            }
        }

        onDispose { dinleyici.remove() }
    }

    Text(baslik, style = MaterialTheme.typography.headlineMedium)

    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
    ) {
        if (mesaj.isNotEmpty()) Text(mesaj)
        satirlar.forEach { (id, durum) ->
            androidx.compose.runtime.key(id) {
                val durumYazisi = when (durum) {
                    "beklemede" -> "Beklemede"
                    "onaylandi" -> "Onaylandı"
                    else -> "Durum bilinmiyor"
                }

                Text("Sipariş ${id.takeLast(6)} · $durumYazisi")

                if (!yoneticiMi && durum == "onaylandi") {
                    SeansZamaniSec(id)
                }
            }
        }
    }
}
@Composable
private fun KullaniciListesi() {var acik by remember { mutableStateOf(false) }

    TextButton(onClick = { acik = true }) { Text("Kullanıcılar") }
    if (!acik) return
    val kullanicilar = remember { FirebaseFirestore.getInstance().collection("kullanicilar") }
    var belgeler by remember { mutableStateOf(emptyList<com.google.firebase.firestore.DocumentSnapshot>()) }
    var mesaj by remember { mutableStateOf("Yükleniyor…") }
    var islenenId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(kullanicilar) {
        val dinleyici = kullanicilar.addSnapshotListener { sonuc, hata ->
            belgeler = sonuc?.documents.orEmpty()
            mesaj = when {
                hata != null -> "Liste okunamadı: ${hata.localizedMessage}"
                belgeler.isEmpty() -> "Kullanıcı bulunamadı."
                else -> ""
            }
        }
        onDispose { dinleyici.remove() }
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { acik = false },
        title = { Text("Kullanıcılar") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(
                    androidx.compose.foundation.rememberScrollState()
                )
            ) {
                if (mesaj.isNotEmpty()) Text(mesaj)

                belgeler.forEach { belge ->
                    val aktif = belge.getBoolean("aktif") == true
                    val rol = belge.getString("rol") ?: "user"
                    val rolAdi = if (rol == "admin") "Yönetici" else "Müşteri"
                    val durum = if (aktif) "Aktif" else "Pasif"
                    Text("${belge.id.takeLast(6)} · $rolAdi · $durum")

                    if (rol == "user") {
                        TextButton(
                            enabled = islenenId == null,
                            onClick = {
                                islenenId = belge.id
                                belge.reference.update("aktif", !aktif)
                                    .addOnCompleteListener { sonuc ->
                                        islenenId = null
                                        if (!sonuc.isSuccessful) {
                                            mesaj = "Durum güncellenemedi: ${sonuc.exception?.localizedMessage}"
                                        }
                                    }
                            }
                        ) { Text(if (aktif) "Dondur" else "Yeniden aç") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { acik = false }) { Text("Kapat") }
        }
    )
}
@Composable
private fun AvroKarsiligi(toplamTL: java.math.BigDecimal) {
    var kur by remember { mutableStateOf<java.math.BigDecimal?>(null) }
    var hata by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        try {
            kur = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val adres = java.net.URL("https://api.frankfurter.dev/v2/rate/try/eur")
                val baglanti = adres.openConnection() as java.net.HttpURLConnection
                try {
                    baglanti.connectTimeout = 8000
                    baglanti.readTimeout = 8000
                    val cevap = baglanti.inputStream.bufferedReader().use { it.readText() }
                    org.json.JSONObject(cevap).getString("rate").toBigDecimal()
                } finally {
                    baglanti.disconnect()
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            hata = true
        }
    }

    val guncelKur = kur
    when {
        guncelKur != null -> {
            val avro = toplamTL.multiply(guncelKur)
            val bicim = java.text.NumberFormat.getCurrencyInstance(
                java.util.Locale.forLanguageTag("tr-TR")
            )
            bicim.currency = java.util.Currency.getInstance("EUR")
            Text("Yaklaşık ${bicim.format(avro)}")
        }
        hata -> Text("Avro karşılığı şu anda alınamadı.")
        else -> Text("Avro karşılığı hesaplanıyor…")
    }
}
@Composable
private fun TakvimeEkle(siparisId: String, baslangic: Long) {
    val context = LocalContext.current
    val istemci = remember(context) {
        com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(context)
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var mesaj by rememberSaveable(baslangic) { mutableStateOf("") }
    var bekliyor by remember { mutableStateOf(false) }
    var kaydedilenAn by rememberSaveable { mutableStateOf<Long?>(null) }
    var istenenAn by rememberSaveable { mutableStateOf<Long?>(null) }

    fun kaydet(token: String?, zaman: Long) {
        if (token == null) {
            mesaj = "Takvim izni alınamadı."
            bekliyor = false
            return
        }
        scope.launch {
            try {
                val kod = takvimeSeansGonder(siparisId, zaman, token)
                if (kod in 200..299 || kod == 409) {
                    kaydedilenAn = zaman
                    mesaj = if (kod == 409) "Bu seans zaten takviminde."
                    else "Seans Google Takvim’e kaydedildi."
                } else {
                    mesaj = "Takvim kaydı başarısız. Google hata kodu: $kod"
                }
            } catch (e: java.io.IOException) {
                mesaj = "Takvime ulaşılamadı. Bağlantını kontrol edip tekrar dene."
            } finally {
                bekliyor = false
            }
        }
    }

    val izinEkrani = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
    ) { sonuc ->
        val zaman = istenenAn
        if (sonuc.resultCode == android.app.Activity.RESULT_OK && zaman != null) {
            try {
                val izin = istemci.getAuthorizationResultFromIntent(sonuc.data)
                kaydet(izin.accessToken, zaman)
            } catch (e: com.google.android.gms.common.api.ApiException) {
                bekliyor = false
                mesaj = "Takvim izni alınamadı. Hata kodu: ${e.statusCode}"
            }
        } else {
            bekliyor = false
            mesaj = "Takvim kaydı iptal edildi."
        }
    }

    Button(
        enabled = !bekliyor && kaydedilenAn != baslangic,
        onClick = {
            bekliyor = true
            mesaj = ""
            istenenAn = baslangic
            val kapsam = com.google.android.gms.common.api.Scope(
                "https://www.googleapis.com/auth/calendar.events.owned"
            )
            val istek = com.google.android.gms.auth.api.identity.AuthorizationRequest
                .builder()
                .setRequestedScopes(listOf(kapsam))
                .build()

            istemci.authorize(istek)
                .addOnSuccessListener { izin ->
                    val pencere = izin.pendingIntent
                    if (izin.hasResolution() && pencere != null) {
                        izinEkrani.launch(
                            androidx.activity.result.IntentSenderRequest.Builder(pencere).build()
                        )
                    } else {
                        kaydet(izin.accessToken, baslangic)
                    }
                }
                .addOnFailureListener {
                    bekliyor = false
                    mesaj = "Takvim izni alınamadı: ${it.localizedMessage}"
                }
        }
    ) {
        Text(if (bekliyor) "Kaydediliyor…" else "Takvimime ekle")
    }

    if (mesaj.isNotEmpty()) Text(mesaj)
}
@Composable
private fun SeansZamaniSec(siparisId: String) {
    val context = LocalContext.current
    var secilenAn by rememberSaveable { mutableStateOf<Long?>(null) }

    TextButton(onClick = {
        val zaman = java.util.Calendar.getInstance()
        secilenAn?.let { zaman.timeInMillis = it }

        val tarihPenceresi = android.app.DatePickerDialog(
            context,
            { _, yil, ay, gun ->
                android.app.TimePickerDialog(
                    context,
                    { _, saat, dakika ->
                        zaman.set(yil, ay, gun, saat, dakika, 0)
                        zaman.set(java.util.Calendar.MILLISECOND, 0)

                        if (zaman.timeInMillis > System.currentTimeMillis()) {
                            secilenAn = zaman.timeInMillis
                        } else {
                            Toast.makeText(context, "Gelecek bir saat seç.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    zaman.get(java.util.Calendar.HOUR_OF_DAY),
                    zaman.get(java.util.Calendar.MINUTE),
                    true
                ).show()
            },
            zaman.get(java.util.Calendar.YEAR),
            zaman.get(java.util.Calendar.MONTH),
            zaman.get(java.util.Calendar.DAY_OF_MONTH)
        )
        tarihPenceresi.datePicker.minDate = System.currentTimeMillis()
        tarihPenceresi.show()
    }) {
        Text(if (secilenAn == null) "Seans zamanı seç" else "Seans zamanını değiştir")
    }

    secilenAn?.let { an ->
        val bicim = java.text.SimpleDateFormat(
            "dd.MM.yyyy HH:mm", java.util.Locale.forLanguageTag("tr-TR")
        )
        Text("Seçilen zaman: ${bicim.format(java.util.Date(an))}")
        TakvimeEkle(siparisId, an)
    }
}
private suspend fun takvimeSeansGonder(
    siparisId: String,
    baslangic: Long,
    token: String
): Int = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val tarihBicimi = java.text.SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US
    ).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }

    fun takvimZamani(an: Long) = org.json.JSONObject()
        .put("dateTime", tarihBicimi.format(java.util.Date(an)))

    val kimlik = java.util.UUID.nameUUIDFromBytes(
        "kocumyanimda:$siparisId:$baslangic".toByteArray(Charsets.UTF_8)
    ).toString().replace("-", "")

    val etkinlik = org.json.JSONObject()
        .put("id", kimlik)
        .put("summary", "Koçum Yanımda · Seans")
        .put("description", "Sipariş numarası: ${siparisId.takeLast(6)}")
        .put("start", takvimZamani(baslangic))
        .put("end", takvimZamani(baslangic + 60 * 60 * 1000L))

    val adres = java.net.URL(
        "https://www.googleapis.com/calendar/v3/calendars/primary/events"
    )
    val baglanti = adres.openConnection() as java.net.HttpURLConnection
    try {
        baglanti.requestMethod = "POST"
        baglanti.connectTimeout = 10000
        baglanti.readTimeout = 10000
        baglanti.doOutput = true
        baglanti.setRequestProperty("Authorization", "Bearer $token")
        baglanti.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        baglanti.outputStream.use {
            it.write(etkinlik.toString().toByteArray(Charsets.UTF_8))
        }
        baglanti.responseCode
    } finally {
        baglanti.disconnect()
    }
}