import { getStatusBadgeClass } from '../utils/roleUtils';

function SignatureBlock({ title, signature, fallbackText = 'Pending signature' }) {
  return (
    <div className="signature-box">
      <div className="signature-box-title">{title}</div>
      {signature ? (
        <>
          <img
            src={signature.signatureDataUrl}
            alt={`${title} electronic signature`}
            className="signature-preview-img"
          />
          <div className="signature-signer-name">{signature.signerPrintedName}</div>
          <div className="signature-signed-at">
            Signed: {new Date(signature.signedAt).toLocaleString()}
          </div>
        </>
      ) : (
        <div className="signature-pending-text">{fallbackText}</div>
      )}
    </div>
  );
}

export default function ConsentFormDetailsCard({
  form,
  studentSignature = null,
  parentResponse = null,
  showParticipantSignatures = false,
  onClose,
}) {
  if (!form) {
    return null;
  }

  return (
    <div className="card official-doc-card">
      <div className="official-doc-banner">
        <div>
          <div className="official-doc-institution">
            University of the Assumption &bull; Official E-ParentConsent Document
          </div>
          <h2 className="official-doc-title">{form.activityTitle}</h2>
          <div className="form-hint" style={{ marginTop: 4 }}>
            Control No: <strong>{form.controlNumber}</strong> &bull; {form.departmentCollege}
          </div>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
          <span className={`badge ${getStatusBadgeClass(form.status)}`}>{form.status}</span>
          {onClose && (
            <button type="button" className="btn btn-outline btn-sm" onClick={onClose}>
              Close
            </button>
          )}
        </div>
      </div>

      {form.latestRejectionComment && form.status === 'REJECTED' && (
        <div className="alert alert-error">
          <strong>President Rejection Remarks:</strong> {form.latestRejectionComment}
        </div>
      )}

      <div className="detail-grid">
        <div>
          <span className="form-label">Activity Date</span>
          <p>{form.activityDate}</p>
        </div>
        <div>
          <span className="form-label">Time</span>
          <p>{form.activityTime}</p>
        </div>
        <div>
          <span className="form-label">Venue</span>
          <p>{form.venue}</p>
        </div>
        <div>
          <span className="form-label">Attire</span>
          <p>{form.attire}</p>
        </div>
        <div>
          <span className="form-label">Adviser</span>
          <p>{form.adviserName}</p>
        </div>
        <div>
          <span className="form-label">Faculty-in-Charge</span>
          <p>{form.facultyInCharge}</p>
        </div>
      </div>

      <div style={{ marginTop: 14 }}>
        <span className="form-label">Activity Description</span>
        <p style={{ marginTop: 4, whiteSpace: 'pre-wrap', lineHeight: 1.6 }}>
          {form.activityDescription}
        </p>
      </div>

      <div style={{ marginTop: 20 }}>
        <h3 className="card-title" style={{ marginBottom: 10 }}>
          Official Signatories
        </h3>
        <div className="signatures-grid">
          <SignatureBlock title="1. Faculty / Adviser" signature={form.facultySignature} />
          <SignatureBlock title="2. University President" signature={form.presidentSignature} />
          <SignatureBlock title="3. Noted by: SDO Director" signature={form.directorSignature} />
          {showParticipantSignatures && (
            <>
              <SignatureBlock
                title="4. Student Signature"
                signature={
                  studentSignature
                    ? {
                        signerPrintedName: studentSignature.studentName,
                        signatureDataUrl: studentSignature.signatureDataUrl,
                        signedAt: studentSignature.signedAt,
                      }
                    : null
                }
                fallbackText="Pending student signature"
              />
              <SignatureBlock
                title={
                  parentResponse
                    ? `5. Parent / Guardian (${parentResponse.decision.replace('_', ' ')})`
                    : '5. Parent / Guardian'
                }
                signature={
                  parentResponse
                    ? {
                        signerPrintedName: parentResponse.parentPrintedName,
                        signatureDataUrl: parentResponse.signatureDataUrl,
                        signedAt: parentResponse.submittedAt,
                      }
                    : null
                }
                fallbackText="Pending parent/guardian signature"
              />
            </>
          )}
        </div>
      </div>

      {!showParticipantSignatures && form.assignedStudents && form.assignedStudents.length > 0 && (
        <div style={{ marginTop: 20 }}>
          <h3 className="card-title" style={{ marginBottom: 10 }}>
            Assigned Students ({form.assignedStudents.length})
          </h3>
          <div className="table-wrapper">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Student Number</th>
                  <th>Name</th>
                  <th>Year &amp; Section</th>
                  <th>Department</th>
                </tr>
              </thead>
              <tbody>
                {form.assignedStudents.map((stu) => (
                  <tr key={stu.studentId}>
                    <td>{stu.studentNumber}</td>
                    <td>{stu.fullName}</td>
                    <td>{stu.yearLevel} - {stu.sectionName}</td>
                    <td>{stu.departmentCollege}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {form.approvalHistory && form.approvalHistory.length > 0 && (
        <div style={{ marginTop: 20 }}>
          <h3 className="card-title" style={{ marginBottom: 10 }}>Approval History</h3>
          <ul className="timeline-list">
            {form.approvalHistory.map((item) => (
              <li key={item.id} className="timeline-item">
                <div>
                  <strong>{item.action}</strong> by {item.actorName} ({item.actorRole})
                </div>
                <div className="form-hint">{new Date(item.actedAt).toLocaleString()}</div>
                {item.comments && <div style={{ marginTop: 4 }}>{item.comments}</div>}
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
