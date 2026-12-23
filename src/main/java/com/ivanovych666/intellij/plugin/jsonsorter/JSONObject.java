package com.ivanovych666.intellij.plugin.jsonsorter;

class JSONObject extends JSONNode<JSONTuple> {
    JSONObject(int start) {
        super(start);
    }

    @Override
    Object value(int index) {
        return get(index).value();
    }
}
