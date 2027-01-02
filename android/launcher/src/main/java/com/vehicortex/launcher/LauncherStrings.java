package com.vehicortex.launcher;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Local UI vocabulary. Keys and stored preferences remain language-independent. */
final class LauncherStrings {
    private static final Map<String,String> TR=new HashMap<>();
    static {
        String[][] pairs={
            {"Download Turkish voice model","Türkçe ses modelini indir"},{"Download","İndir"},{"Downloading","İndiriliyor"},{"Validating model","Model doğrulanıyor"},{"Download from the official Vosk server using your internet connection.","Resmî Vosk sunucusundan internet bağlantınız üzerinden indirilir."},{"Offline speech recognition · no commands executed","Çevrimdışı konuşma tanıma · komut yürütülmez"},
            {"Navigation status","Navigasyon durumu"},{"GPS location unavailable","GPS konumu yok"},{"GPS direction","GPS yönü"},{"Enable GPS direction","GPS yönünü etkinleştir"},{"GPS direction off","GPS yönü kapalı"},{"CarPlay connected · no route data","CarPlay bağlı · rota verisi yok"},{"Projection connected · no route data","Yansıtma bağlı · rota verisi yok"},{"N","K"},{"NE","KD"},{"E","D"},{"SE","GD"},{"S","G"},{"SW","GB"},{"W","B"},{"NW","KB"},
            {"Ready to listen","Dinlemeye hazır"},{"Listening…","Dinliyorum…"},{"Starting microphone…","Mikrofon açılıyor…"},{"Listening ended","Dinleme sona erdi"},{"Start listening","Dinlemeyi başlat"},{"Enable microphone","Mikrofonu etkinleştir"},{"Microphone permission required · Hey Cortex follows settings","Mikrofon izni gerekiyor · Hey Cortex ayarlara göre çalışır"},{"Microphone test only · commands coming later","Mikrofon testi · komut desteği yakında"},{"Microphone unavailable","Mikrofon kullanılamıyor"},{"Try again when the microphone is free","Mikrofon boşta olduğunda tekrar deneyin"},{"Cortex paused","Cortex duraklatıldı"},{"Cortex paused for vehicle or call","Araç veya arama nedeniyle Cortex duraklatıldı"},{"Hey Cortex setup","Hey Cortex kurulumu"},{"Hey Cortex ready","Hey Cortex hazır"},{"Hey Cortex paused","Hey Cortex duraklatıldı"},{"Hey Cortex unavailable","Hey Cortex kullanılamıyor"},{"Wake word works locally while Home is visible","Uyandırma kelimesi ana ekran görünürken yerel çalışır"},{"Voice steering key","Direksiyon sesli komut tuşu"},{"Last OEM key event (type / code / long press)","Son OEM tuş olayı (tip / kod / uzun basma)"},{"Dedicated Android voice key only; OEM mapping pending","Android sesli komut tuşu; OEM eşlemesi bekliyor"},{"Turkish voice model","Türkçe ses modeli"},{"Import Turkish voice model","Türkçe ses modelini yükle"},{"Remove voice model","Ses modelini kaldır"},{"Microphone busy","Mikrofon meşgul"},{"Voice model installed","Ses modeli yüklendi"},{"Voice model import failed","Ses modeli yüklenemedi"},{"Installed","Yüklü"},{"Not installed","Yüklü değil"},{"Importing","Yükleniyor"},{"Cancel","İptal"},{"Remove","Kaldır"},
            {"Route guidance","Navigasyon"},{"Route data unavailable","Rota verisi yok"},{"Now playing","Şu an çalıyor"},
            {"Projection observation","Telefon yansıtma takibi"},{"Wired","Kablolu"},{"Wireless","Kablosuz"},{"Last reported connected","Son bildirim: bağlı"},{"Last reported disconnected","Son bildirim: bağlantı kesildi"},{"Projection observation unavailable","Yansıtma takibi kullanılamıyor"},{"Audio stream","Ses akışı"},{"Phone call","Telefon görüşmesi"},{"Open ZLink","ZLink aç"},{"Unverified OEM events; track and route metadata require a separate source.","Doğrulanmamış OEM olayları; şarkı ve rota verileri ayrı kaynak gerektirir."},
            {"Vehicle Trip A / B","Araç Trip A / B"},{"Trip A / B","Trip A / B"},{"Trip A distance","Trip A mesafe"},{"Trip B distance","Trip B mesafe"},{"Trip A average fuel","Trip A ort. tüketim"},{"Trip B average fuel","Trip B ort. tüketim"},{"Trip A average speed","Trip A ort. hız"},{"Trip B average speed","Trip B ort. hız"},{"Trip A journey time","Trip A seyahat süresi"},{"Trip B journey time","Trip B seyahat süresi"},{"Vehicle trip values are separate from GPS journeys. Direct OEM access is not verified.","Araç yol bilgisayarı GPS yolculuklarından ayrıdır. Doğrudan OEM erişimi henüz doğrulanmadı."},{"Open factory driving data","Fabrika sürüş verilerini aç"},{"Front door packets","Ön kapı paketleri"},{"OEM routes data to another app","OEM veriyi başka uygulamaya yönlendiriyor"},{"OEM door route not reported","OEM kapı veri hedefi bilinmiyor"},{"OEM door route to Vehicortex","OEM kapı veri hedefi Vehicortex"},{"Other opening detected","Diğer açıklık algılandı"},{"Illumination","Aydınlatma"},{"Any opening","Kapı / bagaj"},{"Opening detected","Açıklık algılandı"},{"OEM display data","OEM gösterge verisi"},{"OEM K2401 detected","OEM K2401 algılandı"},{"OEM data not enabled","OEM verisi etkin değil"},{"Last steering key","Son direksiyon tuşu"},{"Volume up","Ses artır"},{"Volume down","Ses azalt"},{"Mute","Sessiz"},{"OEM values are read-only; cached settings do not prove CAN connectivity.","OEM verisi salt okunur; önbellek CAN bağlantısını kanıtlamaz."},
            {"Navigation","Navigasyon"},{"Music","Müzik"},{"Phone","Telefon"},{"Favorite","Favori"},{"Radio","Radyo"},{"OEM radio candidate","OEM radyo adayı"},{"Camera","Kamera"},
            {"Applications","Uygulamalar"},{"Launcher settings","Launcher ayarları"},{"Vehicle data","Araç verileri"},{"GPS journeys","GPS yolculukları"},
            {"PARKED DEMO — NOT LIVE","PARK DEMOSU — CANLI DEĞİL"},{"Local assistant","Yerel asistan"},{"Screen saver","Ekran koruyucu"},
            {"Customize","Özelleştir"},{"Home","Ana ekran"},{"Apps","Uygulamalar"},{"Assistant","Asistan"},{"Inspector","Inspector"},{"Settings","Ayarlar"},
            {"Dark","Koyu"},{"Light","Açık"},{"Auto","Otomatik"},{"Vehicle data unavailable","Araç verisi yok"},{"Speed","Hız"},{"Engine RPM","Motor devri"},
            {"Vehicle status","Araç durumu"},{"Select navigation app","Navigasyon uygulaması seç"},{"Open navigation","Navigasyonu aç"},{"GPS journey","GPS yolculuğu"},
            {"Widget unavailable — remove or replace in settings","Widget yok — ayarlardan kaldır veya değiştir"},{"Widget unavailable","Widget kullanılamıyor"},
            {"Dashboard card","Gösterge kartı"},{"Already shown in another card","Bu veri başka kartta gösteriliyor"},{"Cancel","İptal"},
            {"No verified CAN, OBD or MCU transport attached. GPS, if enabled, is a separately labeled estimate.","Doğrulanmış CAN, OBD veya MCU bağlantısı yok. GPS açıksa ayrı etiketli tahmindir."},
            {"Parked vehicle graphic demo","Park hâlinde araç demosu"},{"DEMO only. Switches change this schematic, never the vehicle.","Yalnızca DEMO. Anahtarlar aracı değil, bu çizimi değiştirir."},
            {"Simulated vehicle","Sanal araç"},{"Return to dashboard","Kokpite dön"},{"Choose app","Uygulama seç"},{"Clear shortcut","Kısayolu temizle"},
            {"Search apps","Uygulama ara"},{"No matching apps","Uygulama bulunamadı"},{"Theme","Tema"},{"Card","Kart"},{"GPS speed","GPS hızı"},
            {"On","Açık"},{"Off","Kapalı"},{"ON","AÇIK"},{"OFF","KAPALI"},{"Bluetooth status permission","Bluetooth durum izni"},
            {"Media notification access (optional)","Medya bildirim erişimi (isteğe bağlı)"},{"Vehicle data / parked demo","Araç verileri / park demosu"},
            {"Screen saver now","Ekran koruyucuyu aç"},{"Idle clock","Boşta saat"},{"Add / replace Android widget","Android widget ekle / değiştir"},
            {"Remove Android widget","Android widget kaldır"},{"Default home app","Varsayılan ana ekran"},{"Android settings","Android ayarları"},
            {"Choose or restore the factory home app in Android settings. Test only while parked.","Android ayarlarında fabrika ana ekranını seç veya geri yükle. Yalnız park hâlinde test et."},
            {"CAN offline","CAN çevrimdışı"},{"Live signals","Canlı sinyaller"},{"CAN readings","CAN verileri"},{"GPS speed unavailable","GPS hızı yok"},{"Not recording","Kayıt yok"},{"Offline","Çevrimdışı"},{"Mobile","Mobil"},{"Network","Ağ"},
            {"BT on","BT açık"},{"BT off","BT kapalı"},{"GPS on","GPS açık"},{"GPS off","GPS kapalı"},{"Unavailable","Bilinmiyor"},{"Stale","Süresi dolmuş"},{"Invalidated","Geçersiz"},{"Future timestamp","Gelecek zaman damgası"},
            {"Precise location not granted; GPS speed unavailable","Hassas konum izni yok; GPS hızı kullanılamıyor"},{"GPS unavailable","GPS kullanılamıyor"},
            {"GPS estimates only. Recording is manual, while Launcher is visible; opening another app stops and saves the trip. No coordinates are stored.","Yalnız GPS tahmini. Kayıt elle başlatılır ve Launcher görünürken sürer; başka uygulama açılırsa durur ve kaydedilir. Koordinat saklanmaz."},
            {"Start GPS journey","GPS yolculuğunu başlat"},{"Stop and save","Durdur ve kaydet"},{"Allow precise location to record a journey","Yolculuk için hassas konum izni ver"},
            {"Clear history","Geçmişi temizle"},{"Delete local journey summaries?","Yerel yolculuk özetleri silinsin mi?"},{"Delete","Sil"},
            {"Album art","Albüm kapağı"},{"Media","Medya"},{"No active source","Aktif kaynak yok"},{"Previous","Önceki"},{"Play or pause","Oynat veya duraklat"},{"Next","Sonraki"},
            {"Volume","Ses"},{"Volume —","Ses —"},{"Open music","Müziği aç"},{"Media action unavailable","Medya işlemi kullanılamıyor"},{"Volume unavailable","Ses kontrolü kullanılamıyor"},
            {"Widget picker unavailable","Widget seçici kullanılamıyor"},{"Widget binding unavailable","Widget bağlanamadı"},{"App unavailable","Uygulama kullanılamıyor"},
            {"Vehicortex Inspector is not installed or visible","Vehicortex Inspector kurulu değil veya görünmüyor"},{"Settings screen unavailable","Ayar ekranı kullanılamıyor"},
            {"Language","Dil"},{"System","Sistem"},{"English","English"},{"Turkish","Türkçe"},
            {"Engine","Motor devri"},{"Coolant","Motor suyu"},{"Fuel","Yakıt"},{"Battery","Akü"},{"Instant fuel","Anlık tüketim"},{"Average fuel","Ortalama tüketim"},
            {"Range","Menzil"},{"Outside","Dış sıcaklık"},{"Steering","Direksiyon açısı"},{"Reverse","Geri vites"},{"Boost","Turbo basıncı"},{"Engine load","Motor yükü"},
            {"DPF load","DPF doluluğu"},{"DPF regeneration","DPF rejenerasyon"},{"Front left tyre","Sol ön lastik"},{"Front right tyre","Sağ ön lastik"},{"Rear left tyre","Sol arka lastik"},{"Rear right tyre","Sağ arka lastik"},
            {"Front park sensor","Ön park sensörü"},{"Rear park sensor","Arka park sensörü"},{"Headlights","Farlar"},{"Front left door","Sol ön kapı"},{"Front right door","Sağ ön kapı"},{"Rear left door","Sol arka kapı"},{"Rear right door","Sağ arka kapı"},
            {"Trunk","Bagaj"},{"Ignition","Kontak"},{"Left indicator","Sol sinyal"},{"Right indicator","Sağ sinyal"},{"Brake light","Fren lambası"},
            {"Destination","Hedef"},{"Saved destinations","Kayıtlı hedefler"},{"Edit destinations","Hedefleri düzenle"},{"Home destination","Ev hedefi"},{"Work destination","İş hedefi"},{"Other destination","Diğer hedef"},
            {"Save","Kaydet"},{"Enter an address or place, or leave blank to remove.","Adres veya yer gir; silmek için boş bırak."},{"No destination saved","Hedef kaydedilmedi"},{"No compatible maps app","Uyumlu harita uygulaması yok"},
            {"Opens a map search; no embedded route or ETA.","Harita aramasını açar; rota veya varış süresi göstermiyor."},
            {"Vehicle color","Araç rengi"},{"Blue","Mavi"},{"Silver","Gümüş"},{"Graphite","Füme"},{"Status unavailable","Durum bilinmiyor"},{"Known","Bilinen"},{"DEMO","DEMO"},
            {"Vehicle status schematic","Araç durum çizimi"},{"gauge","göstergesi"},{"Trip statistics","Yolculuk istatistikleri"},{"Export summary CSV","Özet CSV dışa aktar"},
            {"Export unavailable","Dışa aktarma kullanılamıyor"},{"Export saved","Dışa aktarma kaydedildi"},{"Export failed","Dışa aktarma başarısız"},{"No structured journeys yet","Henüz sayısal yolculuk kaydı yok"},
            {"Legacy summary","Eski özet"},{"Destination too long","Hedef çok uzun"},{"Display scale","Görünüm ölçeği"},{"Compact","Kompakt"},{"Standard","Standart"},{"Large","Büyük"},
            {"PARKED SCENARIO — NOT LIVE","PARK SENARYOSU — CANLI DEĞİL"},{"Synthetic signals only. Never sent to the vehicle.","Yalnızca sentetik sinyaller. Araca gönderilmez."},
            {"Replay scenario","Senaryoyu oynat"},{"Pause scenario","Senaryoyu duraklat"},{"Reset scenario","Senaryoyu sıfırla"},{"Dashboard cards","Gösterge kartları"},{"Reset dashboard cards","Gösterge kartlarını sıfırla"},{"Media source","Medya kaynağı"},
            {"Journey period","Yolculuk dönemi"},{"Last 7 days","Son 7 gün"},{"Last 30 days","Son 30 gün"},{"All journeys","Tüm yolculuklar"},{"Recent journey distances","Son yolculuk mesafeleri"},{"Export summary CSV (all)","Özet CSV dışa aktar (tümü)"},{"REPORTED","Bildirilen"},{"ESTIMATED","Tahmin"},{"SYNTHETIC","Sentetik"},{"avg","ort."},{"max","maks."},{"fixes","ölçüm"},{"min","dk"},{"Status","Durum"}
        };
        for(String[] p:pairs)TR.put(p[0],p[1]);
    }
    static boolean turkish(String preference,Locale system){
        if("tr".equals(preference))return true;if("en".equals(preference))return false;
        return system!=null&&"tr".equals(system.getLanguage());
    }
    static String get(String key,boolean turkish){if(!turkish)return key;String value=TR.get(key);return value==null?key:value;}
}
