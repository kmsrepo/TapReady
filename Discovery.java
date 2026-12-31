package local.nfc.tapready;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.*;
import android.content.res.XmlResourceParser;
import android.nfc.cardemulation.HostApduService;
import org.xmlpull.v1.XmlPullParser;
import java.util.*;

/** Current-profile service declarations, not evidence of active cards or routing. */
final class Discovery {
  static final class Entry {
    final ComponentName id;
    final String app, description, simple, keywords;
    Entry(ServiceInfo s, String app, String description) {
      id = new ComponentName(s.packageName, s.name);
      this.app = app;
      this.description = description;
      simple = s.name.substring(s.name.lastIndexOf('.')+1);
      keywords = (app+" "+description+" "+id.flattenToString()).toLowerCase(Locale.ROOT);
    }
  }
  private static String clean(CharSequence raw) {
    if (raw == null) return "";
    String s = raw.toString().replaceAll("[\\p{Cntrl}\\p{Cf}]+", " ").trim();
    return s.substring(0, Math.min(s.length(), 120));
  }
  static List<Entry> scan(PackageManager pm) {
    Map<ComponentName,Entry> seen = new LinkedHashMap<>();
    Intent query = new Intent(HostApduService.SERVICE_INTERFACE);
    for (ResolveInfo result : pm.queryIntentServices(query, PackageManager.GET_META_DATA)) {
      ServiceInfo s = result.serviceInfo;
      if (s == null || !s.exported || !"android.permission.BIND_NFC_SERVICE".equals(s.permission)
          || pm.checkPermission("android.permission.NFC", s.packageName)!=PackageManager.PERMISSION_GRANTED) continue;
      try (XmlResourceParser xml = s.loadXmlMetaData(pm, HostApduService.SERVICE_META_DATA)) {
        if (xml == null) continue;
        int tag;
        do { tag=xml.next(); } while(tag!=XmlPullParser.START_TAG && tag!=XmlPullParser.END_DOCUMENT);
        if(tag!=XmlPullParser.START_TAG || !"host-apdu-service".equals(xml.getName())) continue;
        String ns="http://schemas.android.com/apk/res/android";
        int ref=xml.getAttributeResourceValue(ns,"description",0);
        String desc=clean(ref!=0 ? pm.getText(s.packageName,ref,s.applicationInfo) : xml.getAttributeValue(ns,"description"));
        String label=clean(s.applicationInfo.loadLabel(pm));
        Entry e=new Entry(s,label.isEmpty()?s.packageName:label,desc);
        seen.put(e.id,e);
      } catch(Exception ignored) { /* Malformed declaration or uninstalled mid-scan. */ }
    }
    return new ArrayList<>(seen.values());
  }
}
