package it.devangarde;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.hcl.domino.data.*;

public class JSONCollection {

    // LinkedHashMap preserves insertion order — columns appear in view order
    protected Map<String, Boolean> columnVisibility = new LinkedHashMap<>();
    protected Map<String, Function<Object, Object>> columnTransformers = new LinkedHashMap<>();

    /**
     * Build from a List<CollectionEntry>, discovering column names from the first entry.
     * defaultVisible controls whether all columns start visible or hidden.
     */
    public JSONCollection(DominoCollection coll, boolean defaultVisible) {
        for (CollectionColumn col : coll.getColumns()) {
        	if (col.getSortConfiguration().isCategory()) continue;
        	boolean visible = defaultVisible;
        	if (col.isHidden()) visible = false;
        	//System.out.println("*** " + col.getItemName() + " visibility=" + (visible ? "TRUE" : "FALSE"));
            this.columnVisibility.put(col.getItemName(), visible);
        }
    }

    public JSONCollection(DominoCollection coll) {
        this(coll, true);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getEntry(CollectionEntry entry) {
        Map<String, Object> ret = new HashMap<>();
        ret.put("@unid", entry.getUNID());

        for (Map.Entry<String, Boolean> col : this.columnVisibility.entrySet()) {
            if (!col.getValue()) continue;

            String itemName = col.getKey();
            List<Object> itemValues = (List<Object>) entry.get(itemName, Object.class, null);

            Object itemValue = null;
            if (itemValues != null && !itemValues.isEmpty()) {
                itemValue = itemValues.get(0);
            }

            // Apply transformer if defined
            if (this.columnTransformers.containsKey(itemName)) {
                itemValue = this.columnTransformers.get(itemName).apply(itemValue);
            }

            // DominoDateTime to ISO-8601 string
            if (itemValue instanceof DominoDateTime) {
                try {
                    ret.put(itemName, ((DominoDateTime) itemValue).toOffsetDateTime().toString());
                } catch (Exception e) {
                    ret.put(itemName, null);
                }
            } else {
                ret.put(itemName, itemValue);
            }
        }

        return ret;
    }

    /**
     * Convert an entire list to a List of Maps, skipping category and total rows.
     */
    public List<Map<String, Object>> getEntries(List<CollectionEntry> entries) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (CollectionEntry entry : entries) {
            if (!entry.isDocument()) continue;
            list.add(this.getEntry(entry));
        }
        return list;
    }

    public void setVisibility(String itemName, boolean visible) {
        if (!this.columnVisibility.containsKey(itemName)) {
            throw new IllegalArgumentException(itemName + " is not a valid column");
        }
        this.columnVisibility.put(itemName, visible);
    }

    public void setTransformer(String itemName, Function<Object, Object> transformer) {
        this.columnTransformers.put(itemName, transformer);
    }

    public Set<String> getColumnNames() {
        return this.columnVisibility.keySet();
    }
}