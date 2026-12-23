package com.ivanovych666.intellij.plugin.jsonsorter;

class JSONArray extends JSONNode<Object> {
    JSONArray(int start) {
        super(start);
    }

    @Override
    Object value(int index) {
        return get(index);
    }
}
