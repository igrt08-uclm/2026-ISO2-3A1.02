package es.uclm.esi.iso2.common.statistics.domain;

/**
 * The occupancy of one room in an operational report (UC16, C9). It is a view and it is not stored.
 */
public class RoomOccupancyEntry {
    private final String room;
    private final long bookedMinutes;
    private final long offeredMinutes;
    private final Double occupancyPercent;

    /**
     * Creates the entry of a room.
     *
     * @param room name of the room
     * @param bookedMinutes minutes booked in the room
     * @param offeredMinutes minutes offered by the schedules of the room
     * @param occupancyPercent booked minutes over offered minutes, null without offered minutes
     */
    public RoomOccupancyEntry(String room, long bookedMinutes, long offeredMinutes, Double occupancyPercent) {
        this.room = room;
        this.bookedMinutes = bookedMinutes;
        this.offeredMinutes = offeredMinutes;
        this.occupancyPercent = occupancyPercent;
    }

    /** Returns the name of the room. */
    public String getRoom() {
        return room;
    }

    /** Returns the minutes booked in the room. */
    public long getBookedMinutes() {
        return bookedMinutes;
    }

    /** Returns the minutes offered by the room. */
    public long getOfferedMinutes() {
        return offeredMinutes;
    }

    /** Returns the occupancy in percent, or null when not available. */
    public Double getOccupancyPercent() {
        return occupancyPercent;
    }
}
