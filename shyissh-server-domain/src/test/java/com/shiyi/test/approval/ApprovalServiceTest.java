package com.shiyi.test.approval;

import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import com.shiyi.domain.approval.service.impl.InMemoryApprovalService;
import org.junit.Test;

import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * T-APR-001~006 / 008~011。
 */
public class ApprovalServiceTest {

    private final InMemoryApprovalService service = new InMemoryApprovalService();

    private Date future() {
        return new Date(System.currentTimeMillis() + 60_000);
    }

    @Test
    public void should_approve() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        assertEquals(ApprovalStatus.APPROVED,
                service.decide(request.getId(), "u1", ApprovalDecision.APPROVE, null).getStatus());
    }

    @Test
    public void should_reject() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        assertEquals(ApprovalStatus.REJECTED,
                service.decide(request.getId(), "u1", ApprovalDecision.REJECT, null).getStatus());
    }

    @Test
    public void should_be_idempotent_on_duplicate_approve() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        service.decide(request.getId(), "u1", ApprovalDecision.APPROVE, null);
        ApprovalRequest second = service.decide(request.getId(), "u1", ApprovalDecision.REJECT, null);
        assertEquals(ApprovalStatus.APPROVED, second.getStatus());
    }

    @Test
    public void should_expire() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", new Date(System.currentTimeMillis() - 1000));
        assertEquals(ApprovalStatus.EXPIRED,
                service.decide(request.getId(), "u1", ApprovalDecision.APPROVE, null).getStatus());
    }

    @Test(expected = SecurityException.class)
    public void should_reject_non_owner() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        service.decide(request.getId(), "u2", ApprovalDecision.APPROVE, null);
    }

    @Test
    public void should_cancel() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        assertEquals(ApprovalStatus.CANCELLED,
                service.decide(request.getId(), "u1", ApprovalDecision.CANCEL, null).getStatus());
    }

    @Test
    public void should_allow_session() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        service.decide(request.getId(), "u1", ApprovalDecision.ALLOW_SESSION, null);
        assertTrue(service.isSessionAllowed("t1"));
    }

    @Test
    public void should_edit_with_new_plan_hash() {
        ApprovalRequest request = service.request("t1", "c1", "u1", "h1", future());
        ApprovalRequest edited = service.decide(request.getId(), "u1", ApprovalDecision.EDIT, "h2");
        assertEquals(ApprovalStatus.EDITED, edited.getStatus());
        assertNotEquals("h1", edited.getPlanHash());
        assertEquals("h2", edited.getPlanHash());
    }
}