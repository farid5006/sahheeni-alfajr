# صحيني الفجر (Sahheeni Al-Fajr)

تطبيق أندرويد عصري ومجاني لمنبهات الصلوات الخمس والمنبه الحر، مصمم بواجهة **Material Design 3** أنيقة ومريحة للعين، ومتوافق **100%** مع قارئات الشاشة (**TalkBack** و**Jieshuo**) للمكفوفين وضعاف البصر.

## أبرز المميزات
- **حساب مواقيت الصلاة محلياً بدون إنترنت:** يعتمد على مكتبة `Adhan` الفلكية الدقيقة، مع التعرف التلقائي على الموقع الجغرافي وضبط طريقة الحساب المناسبة للبلد تلقائياً، إضافة إلى قائمة مدن عربية وعالمية جاهزة.
- **منبه مستقل لكل صلاة:** تشغيل أو إيقاف مستقل للفجر والظهر والعصر والمغرب والعشاء، مع ضبط موعد التنبيه قبل الأذان أو عنده أو بعده (قبل الإقامة)، إضافة إلى منبه حر لوقت ثابت (للقيلولة وغيرها).
- **تحدي الاستيقاظ بالاختيار من متعدد:** لا يتوقف الرنين تلقائياً أبداً، ولا ينطفئ إلا بعد حل مسألة حسابية (أو من 1 إلى 5 مسائل حسب اختيارك) عبر 4 أزرار اختيار من متعدد كبيرة وواضحة، ثم الانتقال لشاشة القرار (إيقاف نهائي أو غفوة).
- **تهدئة الصوت لقارئ الشاشة:** زر «تهدئة الصوت وقراءة المسألة» يخفض الرنين لمدة 45 ثانية وينطق المسألة بوضوح دون تشويش على TalkBack أو Jieshuo، ثم يعيد الصوت تلقائياً إن لم تُحل المسألة.
- **ثبات عالٍ في التنبيه:** يعتمد على `AlarmManager.setAlarmClock` وخدمة Foreground Service لتجاوز وضع السكون العميق، مع إعادة الجدولة تلقائياً بعد كل صلاة وعند إعادة تشغيل الهاتف.

---

## English Summary
**Sahheeni Al-Fajr** is a native Kotlin Android prayer alarm app built with **Material 3** and full **TalkBack / Jieshuo** screen reader accessibility. It calculates prayer times offline using `com.batoulapps.adhan:adhan`, supports customizable pre/at/post-Adhan offsets for all five daily prayers plus a custom nap alarm, and requires solving multiple-choice arithmetic problems with temporary audio ducking before unlocking dismiss or snooze.
