package videocomposer.json;

import java.util.LinkedHashMap;

/**
 * リクエストボディ用のJSONオブジェクトをメソッドチェーンで組み立てるためのクラス。
 * 例: new JsonObject().set("name", "abc").set("count", 1)
 */
public class JsonObject extends LinkedHashMap<String, Object> {
    public JsonObject set(String key, Object value) {
        put(key, value);
        return this;
    }
}
