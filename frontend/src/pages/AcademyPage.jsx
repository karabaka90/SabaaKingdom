import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  APP_AUTH_JWT_KEY,
  activateAcademyYear,
  createAcademyClass,
  createAcademyFamily,
  createAcademyLevel,
  createAcademyStudent,
  createAcademySubject,
  createAcademyTeacher,
  createAcademyYear,
  deleteAcademyClass,
  deleteAcademyFamily,
  deleteAcademyLevel,
  deleteAcademyStudent,
  deleteAcademySubject,
  deleteAcademyTeacher,
  deleteAcademyYear,
  getAcademyDashboard,
  getAcademyDemoInfo,
  getAcademyMe,
  getAcademyOperations,
  getAcademyPeople,
  getAcademySettings,
  saveAcademyAttendance,
  createAcademyTimetableSlot,
  deleteAcademyTimetableSlot,
  createAcademyHomework,
  deleteAcademyHomework,
  provisionTeacherAccount,
  getAcademyGrades,
  createAcademyGrade,
  deleteAcademyGrade,
} from '../api.js';
import { resolveApiError } from '../apiError.js';
import { useUiLanguage } from '../i18n/index.js';
import '../styles/academy.css';

const ADMIN_TABS = ['dashboard', 'attendance', 'timetable', 'homework', 'grades', 'students', 'classes', 'teachers', 'families', 'settings'];
const TEACHER_TABS = ['dashboard', 'classes', 'students', 'attendance', 'homework', 'grades', 'timetable'];
const ATTENDANCE_STATUSES = ['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'];
const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function roleLabel(role, t) {
  const key = `academy.roles.${role}`;
  const v = t(key);
  return v === key ? role : v;
}

function KpiCard({ value, label }) {
  return (
    <div className="academy-kpi-card">
      <div className="value">{value}</div>
      <div className="label">{label}</div>
    </div>
  );
}

function SettingsList({ title, items, activeLabel, onDelete, canManage, emptyLabel, renderLabel }) {
  return (
    <div className="academy-panel">
      <h3>{title}</h3>
      {items.length === 0 ? (
        <p className="text-muted small mb-0">{emptyLabel}</p>
      ) : (
        items.map((item) => (
          <div key={item.id} className="academy-list-row">
            <div>
              {renderLabel ? renderLabel(item) : <strong>{item.label || item.name}</strong>}
              {item.active && activeLabel ? (
                <span className="academy-active-pill ms-2">{activeLabel}</span>
              ) : null}
            </div>
            {canManage ? (
              <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => onDelete(item.id)}>
                ×
              </button>
            ) : null}
          </div>
        ))
      )}
    </div>
  );
}

function DemoBanner({ demo, t }) {
  if (!demo) return null;
  return (
    <div className="alert alert-info small mb-3" role="status">
      <strong>{t('academy.demoTitle')}</strong>
      <div className="mt-1">
        {t('academy.demoSchool', { name: demo.schoolName })}
        <br />
        {t('academy.demoLogin', { email: demo.email, password: demo.passwordHint })}
        <br />
        {t('academy.demoTeacherLogins')}
      </div>
    </div>
  );
}

export default function AcademyPage() {
  const { t } = useUiLanguage();
  const [jwt, setJwt] = useState(() => localStorage.getItem(APP_AUTH_JWT_KEY));
  const [tab, setTab] = useState('dashboard');
  const [tenant, setTenant] = useState(null);
  const [dashboard, setDashboard] = useState(null);
  const [settings, setSettings] = useState(null);
  const [people, setPeople] = useState(null);
  const [operations, setOperations] = useState(null);
  const [grades, setGrades] = useState([]);
  const [opsClassId, setOpsClassId] = useState('');
  const [attendanceDate, setAttendanceDate] = useState(todayIso);
  const [attendanceDraft, setAttendanceDraft] = useState({});
  const [hwTitle, setHwTitle] = useState('');
  const [hwClassId, setHwClassId] = useState('');
  const [hwSubjectId, setHwSubjectId] = useState('');
  const [hwDueDate, setHwDueDate] = useState('');
  const [slotClassId, setSlotClassId] = useState('');
  const [slotSubjectId, setSlotSubjectId] = useState('');
  const [slotTeacherId, setSlotTeacherId] = useState('');
  const [slotDay, setSlotDay] = useState('MONDAY');
  const [slotStart, setSlotStart] = useState('09:00');
  const [slotEnd, setSlotEnd] = useState('10:00');
  const [slotRoom, setSlotRoom] = useState('');
  const [demoInfo, setDemoInfo] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [forbidden, setForbidden] = useState(false);
  const [yearLabel, setYearLabel] = useState('');
  const [levelName, setLevelName] = useState('');
  const [subjectName, setSubjectName] = useState('');
  const [familyName, setFamilyName] = useState('');
  const [teacherFirst, setTeacherFirst] = useState('');
  const [teacherLast, setTeacherLast] = useState('');
  const [className, setClassName] = useState('');
  const [classLevelId, setClassLevelId] = useState('');
  const [classTeacherId, setClassTeacherId] = useState('');
  const [studentFirst, setStudentFirst] = useState('');
  const [studentLast, setStudentLast] = useState('');
  const [studentFamilyId, setStudentFamilyId] = useState('');
  const [studentClassId, setStudentClassId] = useState('');
  const [gradeStudentId, setGradeStudentId] = useState('');
  const [gradeClassId, setGradeClassId] = useState('');
  const [gradeSubjectId, setGradeSubjectId] = useState('');
  const [gradeTitle, setGradeTitle] = useState('');
  const [gradeScore, setGradeScore] = useState('');
  const [gradeMax, setGradeMax] = useState('20');
  const [gradeComment, setGradeComment] = useState('');
  const [gradeDate, setGradeDate] = useState(todayIso);
  const [provisionTeacherId, setProvisionTeacherId] = useState('');
  const [provisionEmail, setProvisionEmail] = useState('');
  const [provisionPassword, setProvisionPassword] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    getAcademyDemoInfo().then(setDemoInfo).catch(() => {});
  }, []);

  useEffect(() => {
    function sync() {
      setJwt(localStorage.getItem(APP_AUTH_JWT_KEY));
    }
    window.addEventListener('sabaa-app-login', sync);
    window.addEventListener('sabaa-app-logout', sync);
    return () => {
      window.removeEventListener('sabaa-app-login', sync);
      window.removeEventListener('sabaa-app-logout', sync);
    };
  }, []);

  const canManage = tenant?.canManageSettings ?? false;
  const isTeacher = tenant?.role === 'TEACHER';
  const canOperate = canManage || isTeacher;

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError('');
    setForbidden(false);
    try {
      const me = await getAcademyMe();
      setTenant(me);
      const teacherOnly = me.role === 'TEACHER' && !me.canManageSettings;
      const classParam = opsClassId ? Number(opsClassId) : undefined;
      const baseFetches = [
        getAcademyDashboard(),
        getAcademyPeople(),
        getAcademyOperations({ date: attendanceDate, classId: classParam }),
        getAcademyGrades({ classId: classParam }),
      ];
      let dash;
      let sett = null;
      let ppl;
      let ops;
      let gradeList;
      if (teacherOnly) {
        [dash, ppl, ops, gradeList] = await Promise.all(baseFetches);
      } else {
        [dash, sett, ppl, ops, gradeList] = await Promise.all([
          getAcademyDashboard(),
          getAcademySettings(),
          getAcademyPeople(),
          getAcademyOperations({ date: attendanceDate, classId: classParam }),
          getAcademyGrades({ classId: classParam }),
        ]);
      }
      setDashboard(dash);
      setSettings(sett);
      setPeople(ppl);
      setOperations(ops);
      setGrades(gradeList || []);
      const draft = {};
      (ops.attendance?.records || []).forEach((r) => {
        draft[r.studentId] = r.status;
      });
      setAttendanceDraft(draft);
    } catch (e) {
      if (e.response?.status === 403) {
        setForbidden(true);
      } else {
        setError(resolveApiError(e, t, 'academy.errorLoad').message);
      }
    } finally {
      setLoading(false);
    }
  }, [t, attendanceDate, opsClassId]);

  useEffect(() => {
    if (!jwt) return;
    loadAll();
  }, [jwt, loadAll]);

  const suggestedYear = useMemo(() => {
    const y = new Date().getFullYear();
    return `${y}-${y + 1}`;
  }, []);

  const filteredStudents = useMemo(() => {
    if (!people?.students) return [];
    if (!opsClassId) return people.students;
    return people.students.filter((s) => String(s.schoolClassId) === String(opsClassId));
  }, [people, opsClassId]);

  const visibleTabs = useMemo(() => {
    if (isTeacher && !canManage) return TEACHER_TABS;
    return ADMIN_TABS;
  }, [isTeacher, canManage]);

  const classFilterLabel = isTeacher && !canManage ? t('academy.myClasses') : t('academy.allClasses');

  const subjects = useMemo(
    () => (people?.subjects?.length ? people.subjects : settings?.subjects || []),
    [people, settings]
  );

  useEffect(() => {
    if (isTeacher && !canManage && tenant?.assignedClassIds?.length && !opsClassId) {
      setOpsClassId(String(tenant.assignedClassIds[0]));
    }
  }, [isTeacher, canManage, tenant, opsClassId]);

  if (!jwt) {
    return (
      <div className="container py-4">
        <DemoBanner demo={demoInfo} t={t} />
        <div className="card academy-gate-card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h5">{t('academy.loginRequired')}</h2>
            <p className="text-muted">{t('academy.loginRequiredBody')}</p>
            <Link className="btn btn-primary" to="/connexion" state={{ from: '/balkiss-academy' }}>
              {t('common.login')}
            </Link>
          </div>
        </div>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="container py-4 text-center">
        <div className="spinner-border text-success" role="status" aria-label={t('common.loading')} />
        <p className="mt-2 text-muted">{t('academy.loading')}</p>
      </div>
    );
  }

  if (forbidden) {
    return (
      <div className="container py-4">
        <DemoBanner demo={demoInfo} t={t} />
        <div className="card academy-gate-card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h5">{t('academy.forbiddenTitle')}</h2>
            <p className="text-muted">{t('academy.forbiddenBody')}</p>
            <Link className="btn btn-outline-primary me-2" to="/inscription/ecole">
              {t('register.schoolTitle')}
            </Link>
            <Link className="btn btn-primary" to="/connexion" state={{ from: '/balkiss-academy' }}>
              {t('common.login')}
            </Link>
          </div>
        </div>
      </div>
    );
  }

  async function reload() {
    await loadAll();
  }

  async function handleCreateYear(e) {
    e.preventDefault();
    if (!yearLabel.trim()) return;
    setSaving(true);
    try {
      await createAcademyYear({ label: yearLabel.trim(), startDate: '', endDate: '', active: false });
      setYearLabel('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateLevel(e) {
    e.preventDefault();
    if (!levelName.trim()) return;
    setSaving(true);
    try {
      const order = (settings?.levels?.length ?? 0) + 1;
      await createAcademyLevel({ name: levelName.trim(), sortOrder: order, active: true });
      setLevelName('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateSubject(e) {
    e.preventDefault();
    if (!subjectName.trim()) return;
    setSaving(true);
    try {
      const order = (settings?.subjects?.length ?? 0) + 1;
      await createAcademySubject({ name: subjectName.trim(), sortOrder: order, active: true });
      setSubjectName('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateFamily(e) {
    e.preventDefault();
    if (!familyName.trim()) return;
    setSaving(true);
    try {
      await createAcademyFamily({ name: familyName.trim(), contactPhone: '', contactEmail: '' });
      setFamilyName('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateTeacher(e) {
    e.preventDefault();
    if (!teacherFirst.trim() || !teacherLast.trim()) return;
    setSaving(true);
    try {
      await createAcademyTeacher({
        firstName: teacherFirst.trim(),
        lastName: teacherLast.trim(),
        email: '',
        phone: '',
      });
      setTeacherFirst('');
      setTeacherLast('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateClass(e) {
    e.preventDefault();
    if (!className.trim() || !classLevelId) return;
    setSaving(true);
    try {
      await createAcademyClass({
        name: className.trim(),
        levelId: Number(classLevelId),
        teacherId: classTeacherId ? Number(classTeacherId) : null,
        capacity: 25,
      });
      setClassName('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateStudent(e) {
    e.preventDefault();
    if (!studentFirst.trim() || !studentLast.trim() || !studentFamilyId) return;
    setSaving(true);
    try {
      await createAcademyStudent({
        firstName: studentFirst.trim(),
        lastName: studentLast.trim(),
        familyId: Number(studentFamilyId),
        schoolClassId: studentClassId ? Number(studentClassId) : null,
        levelId: null,
        birthDate: '',
      });
      setStudentFirst('');
      setStudentLast('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleSaveAttendance() {
    if (!people?.students?.length) return;
    const students = opsClassId
      ? people.students.filter((s) => String(s.schoolClassId) === String(opsClassId))
      : people.students;
    const entries = students.map((s) => ({
      studentId: s.id,
      status: attendanceDraft[s.id] || 'PRESENT',
      note: '',
    }));
    if (!entries.length) return;
    setSaving(true);
    try {
      await saveAcademyAttendance({
        attendanceDate,
        schoolClassId: opsClassId ? Number(opsClassId) : null,
        entries,
      });
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateHomework(e) {
    e.preventDefault();
    if (!hwTitle.trim() || !hwClassId || !hwSubjectId) return;
    setSaving(true);
    try {
      await createAcademyHomework({
        title: hwTitle.trim(),
        schoolClassId: Number(hwClassId),
        subjectId: Number(hwSubjectId),
        description: '',
        dueDate: hwDueDate || '',
      });
      setHwTitle('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateTimetableSlot(e) {
    e.preventDefault();
    if (!slotClassId || !slotSubjectId) return;
    setSaving(true);
    try {
      await createAcademyTimetableSlot({
        schoolClassId: Number(slotClassId),
        subjectId: Number(slotSubjectId),
        teacherId: slotTeacherId ? Number(slotTeacherId) : null,
        dayOfWeek: slotDay,
        startTime: slotStart,
        endTime: slotEnd,
        room: slotRoom,
      });
      setSlotRoom('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleProvisionAccount(e) {
    e.preventDefault();
    if (!provisionTeacherId || !provisionEmail.trim() || !provisionPassword.trim()) return;
    setSaving(true);
    try {
      await provisionTeacherAccount(Number(provisionTeacherId), {
        email: provisionEmail.trim(),
        password: provisionPassword,
      });
      setProvisionTeacherId('');
      setProvisionEmail('');
      setProvisionPassword('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  async function handleCreateGrade(e) {
    e.preventDefault();
    if (!gradeStudentId || !gradeClassId || !gradeSubjectId || !gradeTitle.trim()) return;
    setSaving(true);
    try {
      await createAcademyGrade({
        studentId: Number(gradeStudentId),
        schoolClassId: Number(gradeClassId),
        subjectId: Number(gradeSubjectId),
        title: gradeTitle.trim(),
        score: Number(gradeScore) || 0,
        maxScore: Number(gradeMax) || 20,
        comment: gradeComment,
        gradeDate: gradeDate || todayIso(),
      });
      setGradeTitle('');
      setGradeScore('');
      setGradeComment('');
      await reload();
    } catch (err) {
      setError(resolveApiError(err, t, 'academy.errorSave').message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="container py-3 py-md-4">
      <div className="academy-shell">
        <div className="academy-hero">
          <h1>{t('academy.title')}</h1>
          <p>{isTeacher && !canManage ? t('academy.teacherSubtitle') : t('academy.subtitle')}</p>
          {tenant ? (
            <span className="academy-role-badge">
              {tenant.schoolName} · {roleLabel(tenant.role, t)}
            </span>
          ) : null}
        </div>

        <DemoBanner demo={demoInfo} t={t} />

        {error ? (
          <div className="alert alert-danger" role="alert">
            {error}
          </div>
        ) : null}

        <div className="academy-tabs">
          {visibleTabs.map((id) => (
            <button
              key={id}
              type="button"
              className={`academy-tab${tab === id ? ' active' : ''}`}
              onClick={() => setTab(id)}
            >
              {t(`academy.tabs.${id}`)}
            </button>
          ))}
        </div>

        {tab === 'dashboard' && dashboard ? (
          <>
            <p className="text-muted small mb-3">
              {t('academy.activeYear')}:{' '}
              <strong>{dashboard.activeSchoolYear || t('academy.noActiveYear')}</strong>
            </p>
            <div className="academy-kpi-grid mb-3">
              {isTeacher && !canManage ? (
                <>
                  <KpiCard value={dashboard.studentCount} label={t('academy.kpi.myStudents')} />
                  <KpiCard value={dashboard.classCount} label={t('academy.kpi.myClasses')} />
                  <KpiCard value={dashboard.homeworkCount ?? 0} label={t('academy.kpi.homework')} />
                  <KpiCard value={dashboard.timetableSlotCount ?? 0} label={t('academy.kpi.timetable')} />
                  <KpiCard
                    value={`${dashboard.attendancePresentToday ?? 0}/${dashboard.attendanceTotalToday ?? 0}`}
                    label={t('academy.kpi.attendanceToday')}
                  />
                </>
              ) : (
                <>
                  <KpiCard value={dashboard.studentCount} label={t('academy.kpi.students')} />
                  <KpiCard value={dashboard.teacherCount} label={t('academy.kpi.teachers')} />
                  <KpiCard value={dashboard.classCount} label={t('academy.kpi.classes')} />
                  <KpiCard value={dashboard.familyCount} label={t('academy.kpi.families')} />
                  <KpiCard value={dashboard.levelCount} label={t('academy.kpi.levels')} />
                  <KpiCard value={dashboard.subjectCount} label={t('academy.kpi.subjects')} />
                  <KpiCard value={dashboard.schoolYearCount} label={t('academy.kpi.years')} />
                  <KpiCard value={dashboard.memberCount} label={t('academy.kpi.members')} />
                  <KpiCard value={dashboard.homeworkCount ?? 0} label={t('academy.kpi.homework')} />
                  <KpiCard value={dashboard.timetableSlotCount ?? 0} label={t('academy.kpi.timetable')} />
                  <KpiCard
                    value={`${dashboard.attendancePresentToday ?? 0}/${dashboard.attendanceTotalToday ?? 0}`}
                    label={t('academy.kpi.attendanceToday')}
                  />
                </>
              )}
            </div>
          </>
        ) : null}

        {tab === 'attendance' && people && operations ? (
          <>
            <div className="academy-form-inline mb-3">
              <div>
                <label className="form-label small">{t('academy.attendanceDate')}</label>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={attendanceDate}
                  onChange={(e) => setAttendanceDate(e.target.value)}
                />
              </div>
              <div>
                <label className="form-label small">{t('academy.filterClass')}</label>
                <select
                  className="form-select form-select-sm"
                  value={opsClassId}
                  onChange={(e) => setOpsClassId(e.target.value)}
                >
                  <option value="">{classFilterLabel}</option>
                  {people.classes.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <SettingsList
              title={t('academy.tabs.attendance')}
              items={filteredStudents.map((s) => ({
                id: s.id,
                name: s.firstName + ' ' + s.lastName,
                active: false,
                status: attendanceDraft[s.id] || operations.attendance?.records?.find((r) => r.studentId === s.id)?.status || 'PRESENT',
              }))}
              activeLabel=""
              emptyLabel={t('academy.emptyStudents')}
              canManage={false}
              renderLabel={(item) => (
                <span>
                  {item.name}{' '}
                  {canOperate ? (
                    <select
                      className="form-select form-select-sm d-inline-block w-auto ms-2"
                      value={attendanceDraft[item.id] || item.status}
                      onChange={(e) =>
                        setAttendanceDraft((d) => ({ ...d, [item.id]: e.target.value }))
                      }
                    >
                      {ATTENDANCE_STATUSES.map((st) => (
                        <option key={st} value={st}>
                          {t(`academy.attendanceStatus.${st}`)}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <span className="academy-active-pill ms-2">
                      {t(`academy.attendanceStatus.${item.status}`)}
                    </span>
                  )}
                </span>
              )}
              onDelete={() => {}}
            />
            {canOperate ? (
              <button type="button" className="btn btn-sm btn-primary" disabled={saving} onClick={handleSaveAttendance}>
                {t('academy.saveAttendance')}
              </button>
            ) : null}
          </>
        ) : null}

        {tab === 'timetable' && people && operations ? (
          <>
            <SettingsList
              title={t('academy.tabs.timetable')}
              items={operations.timetable}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyTimetable')}
              canManage={canManage}
              renderLabel={(slot) =>
                `${t(`academy.days.${slot.dayOfWeek}`)} ${slot.startTime}-${slot.endTime} · ${slot.schoolClassName} · ${slot.subjectName}${slot.teacherName ? ` · ${slot.teacherName}` : ''}${slot.room ? ` · ${slot.room}` : ''}`
              }
              onDelete={async (id) => {
                await deleteAcademyTimetableSlot(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline" onSubmit={handleCreateTimetableSlot}>
                <div>
                  <label className="form-label small">{t('academy.classLevel')}</label>
                  <select className="form-select form-select-sm" value={slotClassId} onChange={(e) => setSlotClassId(e.target.value)}>
                    <option value="">{t('academy.selectClass')}</option>
                    {people.classes.map((c) => (
                      <option key={c.id} value={c.id}>{c.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.subjectName')}</label>
                  <select className="form-select form-select-sm" value={slotSubjectId} onChange={(e) => setSlotSubjectId(e.target.value)}>
                    <option value="">{t('academy.selectSubject')}</option>
                    {(settings?.subjects || []).map((s) => (
                      <option key={s.id} value={s.id}>{s.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.slotDay')}</label>
                  <select className="form-select form-select-sm" value={slotDay} onChange={(e) => setSlotDay(e.target.value)}>
                    {DAYS.map((d) => (
                      <option key={d} value={d}>{t(`academy.days.${d}`)}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.slotStart')}</label>
                  <input className="form-control form-control-sm" value={slotStart} onChange={(e) => setSlotStart(e.target.value)} />
                </div>
                <div>
                  <label className="form-label small">{t('academy.slotEnd')}</label>
                  <input className="form-control form-control-sm" value={slotEnd} onChange={(e) => setSlotEnd(e.target.value)} />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>{t('academy.addSlot')}</button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'homework' && people && operations ? (
          <>
            <SettingsList
              title={t('academy.tabs.homework')}
              items={operations.homework}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyHomework')}
              canManage={canOperate}
              renderLabel={(h) =>
                `${h.title} · ${h.schoolClassName} · ${h.subjectName}${h.dueDate ? ` · ${t('academy.dueDate')} ${h.dueDate}` : ''}`
              }
              onDelete={async (id) => {
                await deleteAcademyHomework(id);
                await reload();
              }}
            />
            {canOperate ? (
              <form className="academy-form-inline" onSubmit={handleCreateHomework}>
                <div>
                  <label className="form-label small">{t('academy.hwTitle')}</label>
                  <input className="form-control form-control-sm" value={hwTitle} onChange={(e) => setHwTitle(e.target.value)} />
                </div>
                <div>
                  <label className="form-label small">{t('academy.studentClass')}</label>
                  <select className="form-select form-select-sm" value={hwClassId} onChange={(e) => setHwClassId(e.target.value)}>
                    <option value="">{t('academy.selectClass')}</option>
                    {people.classes.map((c) => (
                      <option key={c.id} value={c.id}>{c.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.subjectName')}</label>
                  <select className="form-select form-select-sm" value={hwSubjectId} onChange={(e) => setHwSubjectId(e.target.value)}>
                    <option value="">{t('academy.selectSubject')}</option>
                    {subjects.map((s) => (
                      <option key={s.id} value={s.id}>{s.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.dueDate')}</label>
                  <input type="date" className="form-control form-control-sm" value={hwDueDate} onChange={(e) => setHwDueDate(e.target.value)} />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>{t('academy.addHomework')}</button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'families' && people ? (
          <>
            <SettingsList
              title={t('academy.tabs.families')}
              items={people.families}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyFamilies')}
              canManage={canManage}
              renderLabel={(f) => `${f.name} (${f.studentCount})`}
              onDelete={async (id) => {
                await deleteAcademyFamily(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline" onSubmit={handleCreateFamily}>
                <div>
                  <label className="form-label small">{t('academy.familyName')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={familyName}
                    onChange={(e) => setFamilyName(e.target.value)}
                    placeholder={t('academy.familyPlaceholder')}
                  />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addFamily')}
                </button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'teachers' && people ? (
          <>
            <SettingsList
              title={t('academy.tabs.teachers')}
              items={people.teachers}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyTeachers')}
              canManage={canManage}
              renderLabel={(x) => (
                <span>
                  {x.firstName} {x.lastName}{' '}
                  <span className="academy-active-pill ms-1">
                    {x.hasLogin ? `${t('academy.teacherHasLogin')}: ${x.loginEmail}` : t('academy.teacherNoLogin')}
                  </span>
                </span>
              )}
              onDelete={async (id) => {
                await deleteAcademyTeacher(id);
                await reload();
              }}
            />
            {canManage ? (
              <>
                <form className="academy-form-inline mb-3" onSubmit={handleCreateTeacher}>
                  <div>
                    <label className="form-label small">{t('academy.teacherFirst')}</label>
                    <input
                      className="form-control form-control-sm"
                      value={teacherFirst}
                      onChange={(e) => setTeacherFirst(e.target.value)}
                    />
                  </div>
                  <div>
                    <label className="form-label small">{t('academy.teacherLast')}</label>
                    <input
                      className="form-control form-control-sm"
                      value={teacherLast}
                      onChange={(e) => setTeacherLast(e.target.value)}
                    />
                  </div>
                  <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                    {t('academy.addTeacher')}
                  </button>
                </form>
                <form className="academy-form-inline" onSubmit={handleProvisionAccount}>
                  <div>
                    <label className="form-label small">{t('academy.tabs.teachers')}</label>
                    <select
                      className="form-select form-select-sm"
                      value={provisionTeacherId}
                      onChange={(e) => setProvisionTeacherId(e.target.value)}
                    >
                      <option value="">{t('academy.selectClass')}</option>
                      {people.teachers.filter((x) => !x.hasLogin).map((x) => (
                        <option key={x.id} value={x.id}>
                          {x.firstName} {x.lastName}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="form-label small">{t('academy.provisionEmail')}</label>
                    <input
                      type="email"
                      className="form-control form-control-sm"
                      value={provisionEmail}
                      onChange={(e) => setProvisionEmail(e.target.value)}
                    />
                  </div>
                  <div>
                    <label className="form-label small">{t('academy.provisionPassword')}</label>
                    <input
                      type="password"
                      className="form-control form-control-sm"
                      value={provisionPassword}
                      onChange={(e) => setProvisionPassword(e.target.value)}
                    />
                  </div>
                  <button type="submit" className="btn btn-sm btn-success" disabled={saving}>
                    {t('academy.provisionAccount')}
                  </button>
                </form>
              </>
            ) : null}
          </>
        ) : null}

        {tab === 'grades' && people ? (
          <>
            <div className="academy-form-inline mb-3">
              <div>
                <label className="form-label small">{t('academy.filterClass')}</label>
                <select
                  className="form-select form-select-sm"
                  value={opsClassId}
                  onChange={(e) => setOpsClassId(e.target.value)}
                >
                  <option value="">{classFilterLabel}</option>
                  {people.classes.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <SettingsList
              title={t('academy.tabs.grades')}
              items={grades}
              activeLabel=""
              emptyLabel={t('academy.emptyGrades')}
              canManage={canOperate}
              renderLabel={(g) =>
                `${g.studentName} · ${g.schoolClassName} · ${g.subjectName} · ${g.title}: ${g.score}/${g.maxScore}${g.gradeDate ? ` (${g.gradeDate})` : ''}`
              }
              onDelete={async (id) => {
                await deleteAcademyGrade(id);
                await reload();
              }}
            />
            {canOperate ? (
              <form className="academy-form-inline" onSubmit={handleCreateGrade}>
                <div>
                  <label className="form-label small">{t('academy.selectStudent')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={gradeStudentId}
                    onChange={(e) => setGradeStudentId(e.target.value)}
                  >
                    <option value="">{t('academy.selectStudent')}</option>
                    {filteredStudents.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.firstName} {s.lastName}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.studentClass')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={gradeClassId}
                    onChange={(e) => setGradeClassId(e.target.value)}
                  >
                    <option value="">{t('academy.selectClass')}</option>
                    {people.classes.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.subjectName')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={gradeSubjectId}
                    onChange={(e) => setGradeSubjectId(e.target.value)}
                  >
                    <option value="">{t('academy.selectSubject')}</option>
                    {subjects.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.gradeTitle')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={gradeTitle}
                    onChange={(e) => setGradeTitle(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.gradeScore')}</label>
                  <input
                    type="number"
                    step="0.5"
                    className="form-control form-control-sm"
                    value={gradeScore}
                    onChange={(e) => setGradeScore(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.gradeMax')}</label>
                  <input
                    type="number"
                    className="form-control form-control-sm"
                    value={gradeMax}
                    onChange={(e) => setGradeMax(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.gradeDate')}</label>
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={gradeDate}
                    onChange={(e) => setGradeDate(e.target.value)}
                  />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addGrade')}
                </button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'classes' && people ? (
          <>
            <SettingsList
              title={t('academy.tabs.classes')}
              items={people.classes}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyClasses')}
              canManage={canManage}
              renderLabel={(c) =>
                `${c.name} · ${c.levelName}${c.teacherName ? ` · ${c.teacherName}` : ''} (${c.studentCount}/${c.capacity})`
              }
              onDelete={async (id) => {
                await deleteAcademyClass(id);
                await reload();
              }}
            />
            {canManage && settings ? (
              <form className="academy-form-inline" onSubmit={handleCreateClass}>
                <div>
                  <label className="form-label small">{t('academy.className')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={className}
                    onChange={(e) => setClassName(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.classLevel')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={classLevelId}
                    onChange={(e) => setClassLevelId(e.target.value)}
                  >
                    <option value="">{t('academy.selectLevel')}</option>
                    {settings.levels.map((l) => (
                      <option key={l.id} value={l.id}>
                        {l.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.classTeacher')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={classTeacherId}
                    onChange={(e) => setClassTeacherId(e.target.value)}
                  >
                    <option value="">{t('academy.optional')}</option>
                    {people.teachers.map((te) => (
                      <option key={te.id} value={te.id}>
                        {te.firstName} {te.lastName}
                      </option>
                    ))}
                  </select>
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addClass')}
                </button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'students' && people ? (
          <>
            <SettingsList
              title={t('academy.tabs.students')}
              items={people.students}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyStudents')}
              canManage={canManage}
              renderLabel={(s) =>
                `${s.firstName} ${s.lastName} · ${s.familyName}${s.schoolClassName ? ` · ${s.schoolClassName}` : ''}`
              }
              onDelete={async (id) => {
                await deleteAcademyStudent(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline" onSubmit={handleCreateStudent}>
                <div>
                  <label className="form-label small">{t('academy.studentFirst')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={studentFirst}
                    onChange={(e) => setStudentFirst(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.studentLast')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={studentLast}
                    onChange={(e) => setStudentLast(e.target.value)}
                  />
                </div>
                <div>
                  <label className="form-label small">{t('academy.studentFamily')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={studentFamilyId}
                    onChange={(e) => setStudentFamilyId(e.target.value)}
                  >
                    <option value="">{t('academy.selectFamily')}</option>
                    {people.families.map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="form-label small">{t('academy.studentClass')}</label>
                  <select
                    className="form-select form-select-sm"
                    value={studentClassId}
                    onChange={(e) => setStudentClassId(e.target.value)}
                  >
                    <option value="">{t('academy.optional')}</option>
                    {people.classes.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addStudent')}
                </button>
              </form>
            ) : null}
          </>
        ) : null}

        {tab === 'settings' && settings ? (
          <>
            {!canManage ? (
              <p className="text-muted">{t('academy.readOnlySettings')}</p>
            ) : null}

            <SettingsList
              title={t('academy.settings.years')}
              items={settings.schoolYears.map((y) => ({ ...y, label: y.label }))}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyYears')}
              canManage={canManage}
              onDelete={async (id) => {
                await deleteAcademyYear(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline mb-3" onSubmit={handleCreateYear}>
                <div>
                  <label className="form-label small">{t('academy.yearLabel')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={yearLabel}
                    onChange={(e) => setYearLabel(e.target.value)}
                    placeholder={suggestedYear}
                  />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addYear')}
                </button>
              </form>
            ) : null}

            {canManage && settings.schoolYears.length > 0 ? (
              <div className="mb-3">
                {settings.schoolYears
                  .filter((y) => !y.active)
                  .map((y) => (
                    <button
                      key={y.id}
                      type="button"
                      className="btn btn-sm btn-outline-success me-2 mb-2"
                      onClick={async () => {
                        await activateAcademyYear(y.id);
                        await reload();
                      }}
                    >
                      {t('academy.activateYear', { label: y.label })}
                    </button>
                  ))}
              </div>
            ) : null}

            <SettingsList
              title={t('academy.settings.levels')}
              items={settings.levels}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptyLevels')}
              canManage={canManage}
              onDelete={async (id) => {
                await deleteAcademyLevel(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline mb-3" onSubmit={handleCreateLevel}>
                <div>
                  <label className="form-label small">{t('academy.levelName')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={levelName}
                    onChange={(e) => setLevelName(e.target.value)}
                    placeholder={t('academy.levelPlaceholder')}
                  />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addLevel')}
                </button>
              </form>
            ) : null}

            <SettingsList
              title={t('academy.settings.subjects')}
              items={settings.subjects}
              activeLabel={t('academy.active')}
              emptyLabel={t('academy.emptySubjects')}
              canManage={canManage}
              onDelete={async (id) => {
                await deleteAcademySubject(id);
                await reload();
              }}
            />
            {canManage ? (
              <form className="academy-form-inline" onSubmit={handleCreateSubject}>
                <div>
                  <label className="form-label small">{t('academy.subjectName')}</label>
                  <input
                    className="form-control form-control-sm"
                    value={subjectName}
                    onChange={(e) => setSubjectName(e.target.value)}
                    placeholder={t('academy.subjectPlaceholder')}
                  />
                </div>
                <button type="submit" className="btn btn-sm btn-primary" disabled={saving}>
                  {t('academy.addSubject')}
                </button>
              </form>
            ) : null}
          </>
        ) : null}
      </div>
    </div>
  );
}
