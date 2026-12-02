package com.example.demo.model.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.demo.model.domain.Member;
import com.example.demo.model.dto.MemberForm;
import com.example.demo.model.dto.MemberResponse;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;
import com.example.demo.model.repository.CommentRepository;
import com.example.demo.model.repository.EnrollmentRepository;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder; // [6주차 ①] 로그인한 사람 확인용
import org.springframework.security.core.userdetails.*; // User, UserDetails 등

@Service // 서비스 등록
public class MemberService implements UserDetailsService { // 로그인을 위한 인터페이스 제공

    @Autowired // ① 필드 추가
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired // SecurityConfig 에 등록한 BCryptPasswordEncoder 주입
    private PasswordEncoder passwordEncoder;

    @Autowired // [11주차] 연습문제 ② : 신청 내역 확인
    private EnrollmentRepository enrollmentRepository;

    // 관리자가 부여할 수 있는 권한 (화면에서 넘어온 값을 그대로 믿지 않는다)
    private boolean isBlank(String value) { return value == null || value.isBlank(); } // 클래스 아래쪽

    private static final List<String> ROLES = List.of("USER", "MANAGER", "ADMIN"); // [6주차 ②] MANAGER 추가


    public Member signup(MemberForm form) { // 회원가입

        if (isBlank(form.getUsername()) || isBlank(form.getPassword()) || isBlank(form.getName())) {
            throw new IllegalArgumentException("아이디, 비밀번호, 이름은 필수입니다.");
            }

        if (memberRepository.existsByUsername(form.getUsername())) {
            throw new IllegalArgumentException("이미 사용 중인 아이디입니다.");
        }

        if (!form.getPassword().equals(form.getPasswordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        Member member = new Member();
        member.setUsername(form.getUsername());
        member.setPassword(passwordEncoder.encode(form.getPassword())); // ★ 암호화
        member.setName(form.getName());
        member.setRole("USER"); // 기본 권한
        return memberRepository.save(member); // INSERT
    }

    @Override // 로그인 시 시큐리티가 자동 호출
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Member member = memberRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("회원 없음 : " + username));

        return User.builder() // 시큐리티용 사용자 객체로 변환
                .username(member.getUsername())
                .password(member.getPassword()) // 암호화 값 - matches()로 비교
                .roles(member.getRole()) // "USER" → ROLE_USER, "MANAGER" → ROLE_MANAGER
                .build();
    }

    // MemberService : 로그인한 아이디로 회원 조회
    public Member findByUsername(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원이 존재하지 않습니다 : " + username));
    }

    public List<Member> findAll() { // MemberService : 전체 회원 (id 순서)
        return memberRepository.findAll(Sort.by("id"));
    }

    @PreAuthorize("hasRole('ADMIN')") // 관리자만 실행 가능 (2차 잠금)
    public Member changeRole(Long id, String newRole) { // 권한 변경
        if (!ROLES.contains(newRole)) { // 허용된 권한만
            throw new IllegalArgumentException("허용되지 않는 권한입니다 : " + newRole);
        }
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        rejectIfMe(member); // [6주차 ①] 본인이면 거부
        member.setRole(newRole);
        return memberRepository.save(member); // UPDATE (id 가 있으면 수정)
    }

    @PreAuthorize("hasRole('ADMIN')") // 관리자만 실행 가능 (2차 잠금)
    public void deleteMember(Long id) { // 회원 삭제
    
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
    
        rejectIfMe(member); // [6주차 ①] 본인이면 거부
    
        // [10주차] 작성한 글이나 댓글이 있는 회원 삭제 방지
        if (postRepository.existsByAuthor(member)
                || commentRepository.existsByAuthor(member)) {
            throw new IllegalArgumentException("작성한 글이나 댓글이 있는 회원은 삭제할 수 없습니다.");
        }
    
        // [11주차] 연습문제 ② : 신청 내역이 있는 회원 삭제 방지
        if (enrollmentRepository.existsByMember(member)) {
            throw new IllegalArgumentException("신청 내역이 있는 회원은 삭제할 수 없습니다.");
        }
    
        memberRepository.delete(member); // DELETE
    }

    // [6주차 ①] 대상이 지금 로그인한 본인이면 예외 (관리자가 0명이 되는 것 방지)
    private void rejectIfMe(Member target) {
        String me = SecurityContextHolder.getContext().getAuthentication().getName();
        if (target.getUsername().equals(me)) {
            throw new IllegalArgumentException("자기 자신의 권한 변경·삭제는 할 수 없습니다.");
        }
    }

    public Optional<Member> findById(Long id) {
        return memberRepository.findById(id);
        }

        public List<MemberResponse> searchMembers(String keyword) {

            List<Member> members;
        
            if (keyword == null || keyword.isBlank()) {
                members = memberRepository.findAll();
            } else {
                members = memberRepository
                    .findByUsernameContainingOrNameContaining(
                        keyword, keyword
                    );
            }
        
            return members.stream()
                    .map(MemberResponse::from)
                    .toList();
        }
}