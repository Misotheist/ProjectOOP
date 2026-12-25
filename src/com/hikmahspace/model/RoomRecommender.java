package com.hikmahspace.model;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Smart recommender: picks free rooms that fit the group, smallest fit first. */
public final class RoomRecommender {

    private RoomRecommender() {
    }

    /**
     * Keeps rooms of the right type ("ANY" matches all), enough seats, and no booking in the slot.
     * Rooms with faulty core equipment go last; otherwise the least wasted seats come first,
     * so small groups do not take big rooms.
     */
    public static List<Room> recommend(List<Room> rooms, String roomType, int groupSize,
                                       Set<Integer> busyRoomIds, Set<Integer> faultyRoomIds) {
        return rooms.stream()
                .filter(r -> "ANY".equals(roomType) || r.getRoomType().equals(roomType))
                .filter(r -> r.getCapacity() >= groupSize && r.getMinPeople() <= groupSize)
                .filter(r -> !busyRoomIds.contains(r.getRoomId()))
                .sorted(Comparator.comparing((Room r) -> faultyRoomIds.contains(r.getRoomId()))
                        .thenComparingInt(r -> r.getCapacity() - groupSize))
                .collect(Collectors.toList());
    }
}
