package it.devangarde;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.function.Function;
import lotus.domino.DateTime;
import lotus.domino.NotesException;
import lotus.domino.View;
import lotus.domino.ViewColumn;
import lotus.domino.ViewEntry;

public class JSONView {
	protected Map<String, Integer> columnPositions = new HashMap<>();
	protected Map<String, Boolean> columnVisibility = new HashMap<>();
	protected Map<String, Function<Object, Object>> columnTransformers = new HashMap<>();
	
	@SuppressWarnings("unchecked")
	public JSONView(View view, boolean defaultVisible) throws NotesException {
		Vector<ViewColumn> design = view.getColumns();
		for (int d = 0; d < design.size(); ++d) {
			ViewColumn col = design.get(d);
			if (!col.isCategory() && !this.columnPositions.containsKey(col.getItemName())) {
				this.columnPositions.put(col.getItemName(), col.getPosition() - 1);
				this.columnVisibility.put(col.getItemName(), col.isHidden() ? false : defaultVisible);
			}
			col.recycle();
		}
	}
	
	public JSONView(View view) throws NotesException {
		this(view, true);
	}
	
	public Map<String, Object> getEntry(ViewEntry entry) throws NotesException {
		Map<String, Object> ret = new HashMap<>();
		ret.put("@unid", entry.getUniversalID());
		
		for (String itemName : this.columnPositions.keySet()) {
			boolean visible = this.columnVisibility.get(itemName);
			if (visible) {
			    int index = this.columnPositions.get(itemName);
			    Object itemValue = entry.getColumnValues().elementAt(index);
			    
			    // Apply transformer if defined
			    if (this.columnTransformers.containsKey(itemName)) itemValue = columnTransformers.get(itemName).apply(itemValue);
			    
			    if (itemValue instanceof DateTime) {
			    	try {
			    		ret.put(itemName, ((DateTime)itemValue).toJavaDate().toInstant().toString() );
			    		((DateTime) itemValue).recycle();
			    	} catch (Exception e) {
			    		ret.put(itemName, null);
			    	}
			    } else {
			    	ret.put(itemName, itemValue);
			    }
			}
		}
		
		return ret;
	}
	
	public void setVisiblility(String itemName, boolean visible) {
		try {
			this.columnVisibility.replace(itemName, visible);
		} catch (NullPointerException ne) {
			throw new NullPointerException(itemName + " is not a valid column");
		}
	}
	
	public void setTransformer(String itemName, Function<Object, Object> transformer) {
		if (this.columnTransformers.containsKey(itemName)) {
			this.columnTransformers.replace(itemName, transformer);
		} else {
			this.columnTransformers.put(itemName, transformer);
		}
	}
	
	public Set<String> getColumnNames() {
		return this.columnPositions.keySet();
	}
	
}