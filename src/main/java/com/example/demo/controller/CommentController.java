
package com.example.demo.controller;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import com.example.demo.model.service.CommentService;

@Controller // 댓글 컨트롤러 : 처리 후 글 상세 화면으로 돌아간다
@RequestMapping("/board/{postId}/comments") // 댓글은 글 아래에 있다 → 주소도 글 아래
public class CommentController {

    @Autowired
    CommentService commentService;

    // 댓글 쓰기 : POST /board/3/comments (로그인 필요)
    @PostMapping
    public String write(
            @PathVariable Long postId,
            @RequestParam(defaultValue = "") String content,
            Principal principal) {

        try {
            commentService.write(postId, content, principal.getName());

            // 댓글 작성 성공 → 해당 게시글의 댓글 위치로 이동
            return "redirect:/board/" + postId + "#comments";

        } catch (IllegalArgumentException e) {

            // 댓글 작성 실패 → 오류 표시와 함께 댓글 위치로 이동
            return "redirect:/board/" + postId + "?commentError#comments";
        }
    }

    @PostMapping("/{id}/delete") // 댓글 삭제 : POST /board/3/comments/7/delete
    public String delete(@PathVariable Long postId, @PathVariable Long id) {
        commentService.delete(id);
        return "redirect:/board/" + postId + "?commentDeleted#comments";
    }
}
