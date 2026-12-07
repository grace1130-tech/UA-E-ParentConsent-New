package edu.ua.parentconsent.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import edu.ua.parentconsent.dto.consent.AssignedStudentDto;
import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.ParentConsentResponseDto;
import edu.ua.parentconsent.dto.consent.SignatureViewDto;
import edu.ua.parentconsent.dto.consent.StudentSignatureDto;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.util.SignatureValidationUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Generates printable/downloadable University of the Assumption E-ParentConsent PDFs
 * containing activity details, university approval signatures, and parent/guardian responses.
 */
@Service
public class ConsentPdfService {

    private static final Color UA_NAVY = new Color(23, 59, 112);
    private static final Color UA_LIGHT_BG = new Color(242, 246, 252);
    private static final Color UA_BORDER = new Color(205, 215, 230);
    private static final DateTimeFormatter TS_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").withZone(ZoneId.systemDefault());

    private final ConsentFormWorkflowService workflowService;
    private final ParentConsentService parentConsentService;
    private final StudentRepository studentRepository;

    public ConsentPdfService(
            ConsentFormWorkflowService workflowService,
            ParentConsentService parentConsentService,
            StudentRepository studentRepository
    ) {
        this.workflowService = workflowService;
        this.parentConsentService = parentConsentService;
        this.studentRepository = studentRepository;
    }

    @Transactional(readOnly = true)
    public byte[] generateConsentSlipPdf(Long formId, Long requestedStudentId, CustomUserPrincipal principal) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }

        ConsentFormDto form;
        Long targetStudentId = requestedStudentId;

        if (principal.getRole() == UserRole.STUDENT) {
            Student student = studentRepository.findByUserId(principal.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Student record not linked to this account."));
            if (requestedStudentId != null && !Objects.equals(requestedStudentId, student.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Students can only download their own consent slip.");
            }
            targetStudentId = student.getId();
            form = workflowService.getStudentApprovedFormById(formId, principal);
        } else if (principal.getRole() == UserRole.FACULTY) {
            form = workflowService.getFacultyFormById(formId, principal);
        } else if (principal.getRole() == UserRole.PRESIDENT) {
            form = workflowService.getPresidentFormById(formId);
        } else if (principal.getRole() == UserRole.DIRECTOR) {
            form = workflowService.getDirectorFormById(formId);
        } else {
            throw new ApiException(HttpStatus.FORBIDDEN, "Unauthorized role for PDF export.");
        }

        AssignedStudentDto targetStudent = null;
        StudentSignatureDto studentSignature = null;
        ParentConsentResponseDto parentResponse = null;
        if (targetStudentId != null) {
            final Long lookupId = targetStudentId;
            targetStudent = form.assignedStudents().stream()
                    .filter(s -> Objects.equals(s.studentId(), lookupId))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "The specified student is not assigned to this consent form."
                    ));
            studentSignature = parentConsentService.getStudentSignatureForFormAndStudent(form.id(), targetStudentId);
            parentResponse = parentConsentService.getResponseForFormAndStudent(form.id(), targetStudentId);
        }

        return renderPdf(form, targetStudent, studentSignature, parentResponse);
    }

    private byte[] renderPdf(
            ConsentFormDto form,
            AssignedStudentDto targetStudent,
            StudentSignatureDto studentSignature,
            ParentConsentResponseDto parentResponse
    ) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.LETTER, 36, 36, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            Font headerTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, Color.WHITE);
            Font headerSubFont = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, new Color(234, 242, 250));
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, UA_NAVY);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, Color.BLACK);
            Font smallFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);

            PdfPTable bannerTable = new PdfPTable(1);
            bannerTable.setWidthPercentage(100);
            bannerTable.setSpacingAfter(8f);
            PdfPCell bannerCell = new PdfPCell();
            bannerCell.setBackgroundColor(UA_NAVY);
            bannerCell.setBorderColor(UA_NAVY);
            bannerCell.setPadding(10f);
            Paragraph uniHeader = new Paragraph("UNIVERSITY OF THE ASSUMPTION", headerTitleFont);
            uniHeader.setAlignment(Element.ALIGN_CENTER);
            bannerCell.addElement(uniHeader);
            Paragraph slipTitle = new Paragraph("OFFICIAL E-PARENT CONSENT SLIP", headerSubFont);
            slipTitle.setAlignment(Element.ALIGN_CENTER);
            bannerCell.addElement(slipTitle);
            bannerTable.addCell(bannerCell);
            document.add(bannerTable);

            Paragraph meta = new Paragraph(
                    "Control No: " + form.controlNumber()
                            + "   |   Status: " + form.status().name()
                            + "   |   College/Dept: " + form.departmentCollege(),
                    smallFont
            );
            meta.setAlignment(Element.ALIGN_CENTER);
            meta.setSpacingAfter(12f);
            document.add(meta);

            // Activity Details Table
            Paragraph actHeader = new Paragraph("ACTIVITY DETAILS", sectionFont);
            actHeader.setSpacingAfter(4f);
            document.add(actHeader);

            PdfPTable detailsTable = new PdfPTable(new float[]{1.2f, 2.8f});
            detailsTable.setWidthPercentage(100);
            detailsTable.setSpacingAfter(12f);
            addDetailRow(detailsTable, "Activity Title", form.activityTitle(), labelFont, valueFont);
            addDetailRow(detailsTable, "Date & Time", form.activityDate() + " | " + form.activityTime(), labelFont, valueFont);
            addDetailRow(detailsTable, "Venue", form.venue(), labelFont, valueFont);
            addDetailRow(detailsTable, "Required Attire", form.attire(), labelFont, valueFont);
            addDetailRow(detailsTable, "Adviser", form.adviserName(), labelFont, valueFont);
            addDetailRow(detailsTable, "Faculty-in-Charge", form.facultyInCharge(), labelFont, valueFont);
            addDetailRow(detailsTable, "Description", form.activityDescription(), labelFont, valueFont);
            document.add(detailsTable);

            // University Signatures
            Paragraph sigHeader = new Paragraph("UNIVERSITY APPROVAL & ACKNOWLEDGMENT", sectionFont);
            sigHeader.setSpacingAfter(4f);
            document.add(sigHeader);

            PdfPTable sigTable = new PdfPTable(3);
            sigTable.setWidthPercentage(100);
            sigTable.setSpacingAfter(14f);
            sigTable.addCell(buildSignatureCell("Faculty / Adviser", form.facultySignature(), labelFont, valueFont, smallFont));
            sigTable.addCell(buildSignatureCell("Noted by: SDO Director", form.directorSignature(), labelFont, valueFont, smallFont));
            sigTable.addCell(buildSignatureCell("University President", form.presidentSignature(), labelFont, valueFont, smallFont));
            document.add(sigTable);

            // Student & Parent/Guardian Section OR Assigned Students Summary
            if (targetStudent != null) {
                Paragraph parentHeader = new Paragraph("STUDENT & PARENT / GUARDIAN CONSENT", sectionFont);
                parentHeader.setSpacingAfter(4f);
                document.add(parentHeader);

                PdfPTable studentTable = new PdfPTable(new float[]{1.4f, 2.6f});
                studentTable.setWidthPercentage(100);
                studentTable.setSpacingAfter(10f);
                addDetailRow(studentTable, "Student Name", targetStudent.fullName(), labelFont, valueFont);
                addDetailRow(studentTable, "Student Number", targetStudent.studentNumber(), labelFont, valueFont);
                addDetailRow(
                        studentTable,
                        "Year & Section",
                        targetStudent.yearLevel() + " - " + targetStudent.sectionName(),
                        labelFont,
                        valueFont
                );

                if (studentSignature != null) {
                    addDetailRow(
                            studentTable,
                            "Student Signature Status",
                            "Signed & Acknowledged (" + TS_FORMAT.format(studentSignature.signedAt()) + ")",
                            labelFont,
                            valueFont
                    );
                } else {
                    addDetailRow(studentTable, "Student Signature Status", "PENDING STUDENT SIGNATURE", labelFont, valueFont);
                }

                if (parentResponse != null) {
                    addDetailRow(
                            studentTable,
                            "Parent Consent Decision",
                            parentResponse.decision().name().replace('_', ' '),
                            labelFont,
                            valueFont
                    );
                    addDetailRow(studentTable, "Parent / Guardian", parentResponse.parentPrintedName(), labelFont, valueFont);
                    addDetailRow(
                            studentTable,
                            "Parent Submitted At",
                            TS_FORMAT.format(parentResponse.submittedAt()),
                            labelFont,
                            valueFont
                    );
                    addDetailRow(
                            studentTable,
                            "Parent Attestation",
                            parentResponse.attestationAccepted()
                                    ? "Confirmed by Parent / Guardian"
                                    : "Not Confirmed",
                            labelFont,
                            valueFont
                    );
                } else {
                    addDetailRow(studentTable, "Parent Consent Decision", "PENDING PARENT / GUARDIAN SUBMISSION", labelFont, valueFont);
                }
                document.add(studentTable);

                Paragraph participantSigHeader = new Paragraph("STUDENT & PARENT / GUARDIAN SIGNATURES", sectionFont);
                participantSigHeader.setSpacingAfter(4f);
                document.add(participantSigHeader);

                PdfPTable participantSigTable = new PdfPTable(2);
                participantSigTable.setWidthPercentage(100);
                participantSigTable.addCell(
                        studentSignature != null
                                ? buildImageSignatureCell(
                                        "4. Student Signature",
                                        studentSignature.studentName(),
                                        studentSignature.signatureDataUrl(),
                                        TS_FORMAT.format(studentSignature.signedAt()),
                                        labelFont,
                                        valueFont,
                                        smallFont
                                )
                                : buildImageSignatureCell(
                                        "4. Student Signature",
                                        "Pending student signature",
                                        null,
                                        null,
                                        labelFont,
                                        valueFont,
                                        smallFont
                                )
                );
                participantSigTable.addCell(
                        parentResponse != null
                                ? buildImageSignatureCell(
                                        "5. Parent / Guardian (" + parentResponse.decision().name().replace('_', ' ') + ")",
                                        parentResponse.parentPrintedName(),
                                        parentResponse.signatureDataUrl(),
                                        TS_FORMAT.format(parentResponse.submittedAt()),
                                        labelFont,
                                        valueFont,
                                        smallFont
                                )
                                : buildImageSignatureCell(
                                        "5. Parent / Guardian",
                                        "Pending parent/guardian signature",
                                        null,
                                        null,
                                        labelFont,
                                        valueFont,
                                        smallFont
                                )
                );
                document.add(participantSigTable);
            } else {
                Paragraph assignedHeader = new Paragraph(
                        "ASSIGNED STUDENTS (" + form.assignedStudents().size() + ")",
                        sectionFont
                );
                assignedHeader.setSpacingAfter(4f);
                document.add(assignedHeader);

                PdfPTable rosterTable = new PdfPTable(new float[]{1.2f, 2.0f, 1.5f, 1.5f});
                rosterTable.setWidthPercentage(100);
                addHeaderCell(rosterTable, "Student No.", labelFont);
                addHeaderCell(rosterTable, "Student Name", labelFont);
                addHeaderCell(rosterTable, "Year & Section", labelFont);
                addHeaderCell(rosterTable, "Department", labelFont);

                for (AssignedStudentDto stu : form.assignedStudents()) {
                    rosterTable.addCell(new Phrase(stu.studentNumber(), valueFont));
                    rosterTable.addCell(new Phrase(stu.fullName(), valueFont));
                    rosterTable.addCell(new Phrase(stu.yearLevel() + " - " + stu.sectionName(), valueFont));
                    rosterTable.addCell(new Phrase(stu.departmentCollege(), valueFont));
                }
                document.add(rosterTable);
            }

            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate consent form PDF.");
        }
    }

    private void addDetailRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBackgroundColor(UA_LIGHT_BG);
        labelCell.setBorderColor(UA_BORDER);
        labelCell.setPadding(6f);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value != null ? value : "—", valueFont));
        valueCell.setBorderColor(UA_BORDER);
        valueCell.setPadding(6f);
        table.addCell(valueCell);
    }

    private void addHeaderCell(PdfPTable table, String text, Font labelFont) {
        PdfPCell cell = new PdfPCell(new Phrase(text, labelFont));
        cell.setBackgroundColor(UA_LIGHT_BG);
        cell.setBorderColor(UA_BORDER);
        cell.setPadding(5f);
        table.addCell(cell);
    }

    private PdfPCell buildSignatureCell(
            String roleTitle,
            SignatureViewDto sig,
            Font labelFont,
            Font valueFont,
            Font smallFont
    ) {
        if (sig == null) {
            return buildImageSignatureCell(roleTitle, "Pending signature", null, null, labelFont, valueFont, smallFont);
        }
        return buildImageSignatureCell(
                roleTitle,
                sig.signerPrintedName(),
                sig.signatureDataUrl(),
                TS_FORMAT.format(sig.signedAt()),
                labelFont,
                valueFont,
                smallFont
        );
    }

    private PdfPCell buildImageSignatureCell(
            String title,
            String printedName,
            String signatureDataUrl,
            String timestampText,
            Font labelFont,
            Font valueFont,
            Font smallFont
    ) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(UA_BORDER);
        cell.setPadding(8f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph titlePara = new Paragraph(title, labelFont);
        titlePara.setAlignment(Element.ALIGN_CENTER);
        titlePara.setSpacingAfter(4f);
        cell.addElement(titlePara);

        byte[] imgBytes = SignatureValidationUtil.decodeSignatureImageBytes(signatureDataUrl);
        if (imgBytes != null) {
            try {
                Image sigImg = Image.getInstance(imgBytes);
                sigImg.scaleToFit(120f, 48f);
                sigImg.setAlignment(Element.ALIGN_CENTER);
                cell.addElement(sigImg);
            } catch (DocumentException | java.io.IOException ignored) {
                // Fall back to printed name only if image cannot be embedded
            }
        }

        Paragraph namePara = new Paragraph(printedName != null ? printedName : "—", valueFont);
        namePara.setAlignment(Element.ALIGN_CENTER);
        namePara.setSpacingBefore(4f);
        cell.addElement(namePara);

        if (timestampText != null) {
            Paragraph tsPara = new Paragraph(timestampText, smallFont);
            tsPara.setAlignment(Element.ALIGN_CENTER);
            cell.addElement(tsPara);
        }
        return cell;
    }
}
