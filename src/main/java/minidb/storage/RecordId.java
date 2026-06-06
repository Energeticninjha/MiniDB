package minidb.storage;

import java.io.Serializable;
import java.util.Objects;

/**
 * Record ID (RID).
 * CS Concept: Row Identification.
 * Represents the physical location of a record in the database.
 * It consists of the Page ID where the record is stored, and the Slot ID within that page.
 */
public class RecordId implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int pageId;
    private final int slotId;

    public RecordId(int pageId, int slotId) {
        this.pageId = pageId;
        this.slotId = slotId;
    }

    public int getPageId() { return pageId; }
    public int getSlotId() { return slotId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RecordId recordId = (RecordId) o;
        return pageId == recordId.pageId && slotId == recordId.slotId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageId, slotId);
    }

    @Override
    public String toString() {
        return "RecordId(" + pageId + ", " + slotId + ")";
    }
}
