package com.hikmahspace.model;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/** Quick self-check for the calculation and recommender modules. Run as a Java Application. */
public class UtilizationCalculatorCheck {

    public static void main(String[] args) {
        check(UtilizationCalculator.utilizationPercent(10, 10, 5) == 20.0, "10h of 50h = 20%");
        check(UtilizationCalculator.utilizationPercent(80, 10, 5) == 100.0, "capped at 100%");
        check(UtilizationCalculator.utilizationPercent(5, 0, 5) == 0.0, "no open hours = 0%");
        check(UtilizationCalculator.congestionLevel(3, 10).equals("LOW"), "30% = LOW");
        check(UtilizationCalculator.congestionLevel(5, 10).equals("MODERATE"), "50% = MODERATE");
        check(UtilizationCalculator.congestionLevel(8, 10).equals("PEAK"), "80% = PEAK");

        Room big = room(1, "SEMINAR", 40);
        Room small = room(2, "SEMINAR", 10);
        Room busy = room(3, "SEMINAR", 12);
        Room net = room(4, "VIEWING", 30);
        Room faulty = room(5, "SEMINAR", 8);
        List<Room> all = List.of(big, small, busy, net, faulty);
        List<Room> got = RoomRecommender.recommend(all, "SEMINAR", 8, Set.of(3), Set.of(5));
        check(got.equals(List.of(small, big, faulty)), "recommender: fit first, busy removed, faulty last");
        check(RoomRecommender.recommend(all, "SEMINAR", 50, Set.of(), Set.of()).isEmpty(), "no room big enough");
        check(RoomRecommender.recommend(all, "ANY", 30, Set.of(), Set.of()).equals(List.of(net, big)), "ANY");
        Room discussion = room(6, "DISCUSSION", 8);
        discussion.setMinPeople(4);
        check(RoomRecommender.recommend(List.of(discussion), "ANY", 2, Set.of(), Set.of()).isEmpty(), "discussion room needs 4+");
        check(RoomRecommender.recommend(List.of(discussion), "ANY", 4, Set.of(), Set.of()).size() == 1, "4 people fit");
        java.time.LocalDate friday = java.time.LocalDate.of(2026, 12, 11);
        check(com.hikmahspace.view.Pickers.hitsFridayBreak(friday, LocalTime.of(12, 0), LocalTime.of(14, 0)), "Friday 12-2 hits prayer break");
        check(!com.hikmahspace.view.Pickers.hitsFridayBreak(friday, LocalTime.of(10, 0), LocalTime.of(12, 0)), "Friday 10-12 is fine");
        check(!com.hikmahspace.view.Pickers.hitsFridayBreak(friday, LocalTime.of(15, 0), LocalTime.of(17, 0)), "Friday from 3 PM is fine");
        check(!com.hikmahspace.view.Pickers.hitsFridayBreak(friday.minusDays(1), LocalTime.of(12, 0), LocalTime.of(14, 0)), "Thursday has no break");
        check(!com.hikmahspace.view.Pickers.isOpenDay(friday.plusDays(1)) && !com.hikmahspace.view.Pickers.isOpenDay(friday.plusDays(2))
                && com.hikmahspace.view.Pickers.isOpenDay(friday), "closed Saturday and Sunday");
        List<BookingDAO.Slot> day = List.of(
                new BookingDAO.Slot(1, LocalTime.of(8, 0), LocalTime.of(10, 0)),
                new BookingDAO.Slot(1, LocalTime.of(10, 0), LocalTime.of(12, 0)),
                new BookingDAO.Slot(2, LocalTime.of(9, 0), LocalTime.of(11, 0)));
        check(UtilizationCalculator.busyRooms(day, LocalTime.of(10, 0), LocalTime.of(12, 0)) == 2, "overlap, room counted once");
        check(UtilizationCalculator.busyRooms(day, LocalTime.of(12, 0), LocalTime.of(14, 0)) == 0, "touching end is free");
        check(UserDAO.nextId("B", "B032310009", "B032310001").equals("B032310010"), "ID keeps its width");
        check(UserDAO.checkMatric("B032310001") == null && UserDAO.checkMatric(" d032310001 ") == null, "valid matric");
        for (String bad : new String[] {"", "B03231000", "B0323100011", "X032310001", "BB32310001", "B03231O001", "032310001"}) {
            check(UserDAO.checkMatric(bad) != null, "invalid matric " + bad);
        }
        check(UserDAO.nextId("STF", null, "STF1001").equals("STF1001"), "first lecturer ID");
        check(UserDAO.nextId("STF", "STF1001", "STF1001").equals("STF1002"), "next lecturer ID");
        check(UserDAO.nameFromEmail("ali.ahmad99@student.utem.edu.my").equals("Ali Ahmad"), "name from email");
        check(UserDAO.checkRegistration("ali@utem.edu.my", "secret1") == null, "valid sign-up");
        for (String ok : new String[] {"ali@utem.edu.my", "ali.ahmad+lab@student.utem.edu.my", "B032310001@student.utem.edu.my",
                "siti_aminah@gmail.com", "a-b@my-mail.co"}) {
            check(UserDAO.isValidEmail(ok), "valid email " + ok);
        }
        for (String bad : new String[] {"", "ali", "ali@", "@utem.edu.my", "ali@utem", "ali@utem.c", "ali..ahmad@utem.edu.my",
                ".ali@utem.edu.my", "ali.@utem.edu.my", "ali@-utem.edu.my", "ali@utem-.edu.my", "ali@utem..my", "ali ahmad@utem.edu.my",
                "ali@utem.edu.my.", "ali@@utem.edu.my", "ali@utem.edu.m1", "a".repeat(95) + "@x.com"}) {
            check(!UserDAO.isValidEmail(bad), "invalid email " + bad);
        }
        check(UserDAO.checkRegistration("ali@", "secret1") != null, "bad email");
        check(UserDAO.checkRegistration("ali@utem.edu.my", "123") != null, "short password");
        System.out.println("All calculation checks passed.");
    }

    private static Room room(int id, String spec, int capacity) {
        Room r = new Room();
        r.setRoomId(id);
        r.setRoomType(spec);
        r.setCapacity(capacity);
        return r;
    }

    private static void check(boolean ok, String name) {
        if (!ok) {
            throw new AssertionError("Failed: " + name);
        }
    }
}
