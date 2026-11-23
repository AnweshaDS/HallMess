package com.hallmess.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// Other modules (selections, tokens, meal-off periods) store this entity's id as a plain residentId.
@Entity
@Table(name = "residents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_resident_user", columnNames = "user_id"),
                @UniqueConstraint(name = "uk_resident_student_id", columnNames = "student_id")
        })
public class Resident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "student_id", nullable = false, length = 30)
    private String studentId;

    @Column(name = "room_no", nullable = false, length = 20)
    private String roomNo;

    @Column(name = "hall_name", nullable = false, length = 100)
    private String hallName;

    @Column(nullable = false)
    private boolean active = true;

    protected Resident() {
    }

    public Resident(User user, String studentId, String roomNo, String hallName) {
        this.user = user;
        this.studentId = studentId;
        this.roomNo = roomNo;
        this.hallName = hallName;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public String getHallName() { return hallName; }
    public void setHallName(String hallName) { this.hallName = hallName; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
