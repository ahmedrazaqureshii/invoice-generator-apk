package org.json;
import java.util.ArrayList;
import java.util.List;
public class JSONArray {
    final List<Object> list = new ArrayList<>();
    public JSONArray() {}
    public JSONArray(String json) throws JSONException {}
    public JSONArray put(Object v) { list.add(v); return this; }
    public int length() { return list.size(); }
    public JSONObject getJSONObject(int i) { return (JSONObject) list.get(i); }
    public JSONObject optJSONObject(int i) {
        Object v = i < list.size() ? list.get(i) : null;
        return v instanceof JSONObject ? (JSONObject) v : null;
    }
    public String toString() { return "[]"; }
}
