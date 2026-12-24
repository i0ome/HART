# HART

تطبيق فاضي جاهز للبرمجة. المستودع: https://github.com/i0ome/HART

## الملفات وفايدتها

- `source/java/com/hart/app/MainActivity.java` — **ملف البرمجة**: هذا اللي تعدّل فيه وتبرمج التطبيق. ابدأ تحت تعليق «ابدأ برمجتك هنا». قسم التحديثات في آخره جاهز.
- `source/version.json` — **ملف رفع التحديثات**: فيه رقم النسخة ورابط التطبيق. ينرفع للمستودع آخر شيء.
- `HART.apk.b64` — التطبيق الجاهز مرفوع كملف نصي، والتطبيق ينزّله ويثبّته تحديثًا.
- `source/AndroidManifest.xml` — اسم التطبيق ورقم النسخة والصلاحيات.
- `source/build.sh` — يبني `HART.apk` من ملف البرمجة.
- `source/java/com/hart/app/HartFileProvider.java` — يسلّم ملف التحديث لمثبّت أندرويد. لا يحتاج تعديل.

## إذا تبغى تعدّل أو تضيف شي

1. عدّل `MainActivity.java`.
2. ارفع رقم النسخة في مكانين: `AndroidManifest.xml` (`versionCode` و`versionName`) و`version.json` (نفس الرقمين).
3. ابنِ التطبيق: `bash source/build.sh`
4. حوّل الناتج لنص: `base64 -w 76 HART.apk > HART.apk.b64`
5. ارفع للمستودع بهذا الترتيب: `HART.apk.b64` أولًا، ثم `version.json` آخر شيء عشان يعلن التحديث.
