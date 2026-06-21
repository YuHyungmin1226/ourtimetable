import React, { useEffect, useMemo, useState } from 'react';

type Role = 'ADMIN' | 'TEACHER' | 'STUDENT';
type WeekMode = 'THIS_WEEK' | 'NEXT_WEEK';

interface Slot {
  id?: number;
  dayOfWeek: number;
  period: number;
  subjectName: string;
  teacherName: string;
  grade: number;
  classNumber: number;
}

interface Change {
  id: number;
  changeType: string;
  reason: string;
  createdAt: string;
  status: 'ACTIVE' | 'CANCELLED';
}

interface ParsedChangeTarget {
  grade: number;
  classNumber: number;
  dayOfWeek: number;
  period: number;
}

const ROLES: Role[] = ['STUDENT', 'TEACHER', 'ADMIN'];
const DAYS = ['월', '화', '수', '목', '금'];
const DAY_NAME_TO_NUMBER: Record<string, number> = {
  월요일: 1,
  화요일: 2,
  수요일: 3,
  목요일: 4,
  금요일: 5,
};

const weekLabels: Record<WeekMode, string> = {
  THIS_WEEK: '이번 주',
  NEXT_WEEK: '다음 주',
};

const parseRole = (value: string): Role | null => (ROLES.includes(value as Role) ? (value as Role) : null);

const parseChangeTarget = (reason: string): ParsedChangeTarget | null => {
  const match = reason.match(/\[(\d+)-(\d+)\s+(월요일|화요일|수요일|목요일|금요일)\s+(\d+)교시\]/);
  if (!match) return null;

  return {
    grade: Number(match[1]),
    classNumber: Number(match[2]),
    dayOfWeek: DAY_NAME_TO_NUMBER[match[3]],
    period: Number(match[4]),
  };
};

const getCurrentSchoolPeriod = (): { dayOfWeek: number; period: number } | null => {
  const now = new Date();
  const dayOfWeek = now.getDay();
  if (dayOfWeek < 1 || dayOfWeek > 5) return null;

  const minutes = now.getHours() * 60 + now.getMinutes();
  const starts = [9 * 60, 10 * 60, 11 * 60, 12 * 60, 13 * 60 + 30, 14 * 60 + 30, 15 * 60 + 30];
  const periodIndex = starts.findIndex((start) => minutes >= start && minutes < start + 50);

  return periodIndex === -1 ? null : { dayOfWeek, period: periodIndex + 1 };
};

const App: React.FC = () => {
  const [role, setRole] = useState<Role>('STUDENT');
  const [schoolName, setSchoolName] = useState('우리학교');
  const [schoolCode, setSchoolCode] = useState('0000');
  const [teacherName, setTeacherName] = useState('');
  const [weekMode, setWeekMode] = useState<WeekMode>('THIS_WEEK');
  const [maxGrade, setMaxGrade] = useState(3);
  const [maxClass, setMaxClass] = useState(10);
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [grade, setGrade] = useState(1);
  const [classNum, setClassNum] = useState(1);
  const [slots, setSlots] = useState<Slot[]>([]);
  const [history, setHistory] = useState<Change[]>([]);
  const [isEditing, setIsEditing] = useState(false);
  const [showHistory, setShowHistory] = useState(false);
  const [currentSlot, setCurrentSlot] = useState<Partial<Slot>>({});
  const [swapMode, setSwapMode] = useState(false);
  const [selectedForSwap, setSelectedForSwap] = useState<Slot | null>(null);
  const [adminAuthHeader, setAdminAuthHeader] = useState<string | null>(null);
  const [csrfToken, setCsrfToken] = useState<string | null>(null);

  const getAdminHeaders = (contentType?: string): HeadersInit => ({
    ...(contentType ? { 'Content-Type': contentType } : {}),
    ...(adminAuthHeader ? { Authorization: adminAuthHeader } : {}),
    ...(csrfToken ? { 'X-XSRF-TOKEN': csrfToken } : {}),
  });

  const fetchTimetable = async () => {
    try {
      const url = role === 'TEACHER'
        ? `/api/v1/timetables/1/teacher-view?teacherName=${encodeURIComponent(teacherName.trim())}`
        : `/api/v1/timetables/1/view?grade=${grade}&classNumber=${classNum}`;

      const response = await fetch(url);
      if (response.ok) {
        const data: Slot[] = await response.json();
        setSlots(data);
      }
    } catch (error) {
      console.error(error);
    }
  };

  const fetchHistory = async (authorization = adminAuthHeader) => {
    try {
      const response = await fetch(`/api/v1/timetables/1/history`, {
        headers: authorization ? { Authorization: authorization } : {},
      });
      if (response.ok) setHistory(await response.json());
    } catch (error) {
      console.error(error);
    }
  };

  useEffect(() => {
    fetch('/api/v1/auth/csrf')
      .then((response) => (response.ok ? response.json() as Promise<{ token: string }> : Promise.resolve(null)))
      .then((data) => setCsrfToken(data?.token ?? null))
      .catch(console.error);
  }, []);

  useEffect(() => {
    const url = role === 'TEACHER'
      ? `/api/v1/timetables/1/teacher-view?teacherName=${encodeURIComponent(teacherName.trim())}`
      : `/api/v1/timetables/1/view?grade=${grade}&classNumber=${classNum}`;

    fetch(url)
      .then((response) => (response.ok ? response.json() as Promise<Slot[]> : Promise.resolve([])))
      .then((data) => {
        setSlots(data);
      })
      .catch(console.error);
  }, [grade, classNum, role, teacherName]);

  useEffect(() => {
    fetch(`/api/v1/timetables/1/history`)
      .then((response) => (response.ok ? response.json() as Promise<Change[]> : Promise.resolve([])))
      .then(setHistory)
      .catch(console.error);
  }, []);

  const recentHistory = useMemo(() => history.slice(-4).reverse(), [history]);

  const changedTargets = useMemo(
    () => history
      .filter((item) => item.status === 'ACTIVE')
      .map((item) => parseChangeTarget(item.reason))
      .filter((target): target is ParsedChangeTarget => target !== null),
    [history],
  );

  const currentPeriod = useMemo(() => getCurrentSchoolPeriod(), []);

  const handleRoleChange = async (newRole: string) => {
    const parsedRole = parseRole(newRole);
    if (!parsedRole) return;

    if (parsedRole === 'ADMIN') {
      const username = window.prompt('관리자 아이디:', 'admin');
      if (!username) return;

      const password = window.prompt('관리자 비밀번호:');
      if (!password) return;

      const authorization = `Basic ${window.btoa(`${username}:${password}`)}`;
      const response = await fetch('/api/v1/auth/admin', {
        headers: { Authorization: authorization },
      });

      if (response.ok) {
        setAdminAuthHeader(authorization);
        setRole('ADMIN');
        await fetchHistory(authorization);
      } else {
        setAdminAuthHeader(null);
        alert('관리자 인증에 실패했습니다.');
      }
      return;
    }

    setAdminAuthHeader(null);
    setRole(parsedRole);
  };

  const handleAdminLogout = () => {
    setAdminAuthHeader(null);
    setRole('STUDENT');
    setHistory([]);
    setSwapMode(false);
    setSelectedForSwap(null);
    setIsEditing(false);
  };

  const getSlot = (day: number, period: number) => slots.find((slot) => slot.dayOfWeek === day && slot.period === period);

  const isChangedSlot = (slot: Slot | undefined, day: number, period: number) => {
    if (!slot) return false;
    return changedTargets.some((target) => (
      target.grade === slot.grade
      && target.classNumber === slot.classNumber
      && target.dayOfWeek === day
      && target.period === period
    ));
  };

  const isCurrentPeriod = (day: number, period: number) => currentPeriod?.dayOfWeek === day && currentPeriod.period === period;

  const saveSlot = async () => {
    await fetch('/api/v1/timetables/1/slots', {
      method: 'POST',
      headers: getAdminHeaders('application/json'),
      body: JSON.stringify({ ...currentSlot, grade, classNumber: classNum }),
    });
    setIsEditing(false);
    await fetchTimetable();
    await fetchHistory();
  };

  const deleteSlot = async () => {
    if (!currentSlot.id) {
      setIsEditing(false);
      return;
    }
    const response = await fetch(`/api/v1/timetables/1/slots/${currentSlot.id}`, {
      method: 'DELETE',
      headers: getAdminHeaders(),
    });
    if (!response.ok) {
      alert('수업을 비우지 못했습니다.');
      return;
    }
    setIsEditing(false);
    await fetchTimetable();
    await fetchHistory();
  };

  const handleFileUpload = (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (file) {
      const formData = new FormData();
      formData.append('file', file);
      fetch('/api/v1/timetables/1/excel/upload', { method: 'POST', headers: getAdminHeaders(), body: formData })
        .then((res) => { if (res.ok) return Promise.all([fetchTimetable(), fetchHistory()]); })
        .catch(console.error);
    }
  };

  const downloadExcel = async () => {
    const response = await fetch('/api/v1/timetables/1/excel/download', { headers: getAdminHeaders() });
    if (!response.ok) {
      alert('엑셀 내보내기에 실패했습니다.');
      return;
    }

    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'timetable.xlsx';
    link.click();
    URL.revokeObjectURL(url);
  };

  const handleCellClick = (day: number, period: number) => {
    if (role !== 'ADMIN') return;
    const slot = getSlot(day, period);
    if (swapMode) {
      if (!selectedForSwap) {
        if (slot) setSelectedForSwap(slot);
      } else if (slot && selectedForSwap.id !== slot.id) {
        fetch(`/api/v1/timetables/1/swap?slotAId=${selectedForSwap.id}&slotBId=${slot.id}`, { method: 'POST', headers: getAdminHeaders() })
          .then(() => Promise.all([fetchTimetable(), fetchHistory()]))
          .then(() => { setSwapMode(false); setSelectedForSwap(null); })
          .catch(console.error);
      } else {
        setSwapMode(false);
        setSelectedForSwap(null);
      }
    } else {
      setCurrentSlot(slot || { dayOfWeek: day, period, subjectName: '', teacherName: '' });
      setIsEditing(true);
    }
  };

  const pageTitle = role === 'TEACHER'
    ? (teacherName ? `${teacherName} 선생님 시간표` : '교사용 시간표')
    : role === 'STUDENT'
      ? `${schoolName || '학교'} ${grade}학년 ${classNum}반`
      : '관리자 시간표 대시보드';

  const pageDescription = swapMode
    ? (selectedForSwap ? '교체할 대상 수업을 선택하세요.' : '교체를 시작할 수업을 선택하세요.')
    : `${weekLabels[weekMode]} 기준으로 변경 사항을 확인합니다.`;

  return (
    <div className="app-container">
      <aside className="sidebar">
        <div className="logo">
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" /><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" /></svg>
          OurTimetable
        </div>

        <div className="sidebar-nav">
          <span className="nav-label">사용자 모드</span>
          <div className="select-wrapper">
            <select className="form-control" value={role} onChange={(event) => handleRoleChange(event.target.value)}>
              <option value="STUDENT">학생용</option>
              <option value="TEACHER">교사용</option>
              <option value="ADMIN">관리자</option>
            </select>
          </div>

          {role === 'STUDENT' && (
            <>
              <span className="nav-label">1. 학교 검색</span>
              <input className="form-control" value={schoolName} onChange={(event) => setSchoolName(event.target.value)} placeholder="학교명을 입력하세요" />
            </>
          )}

          {role === 'TEACHER' && (
            <>
              <span className="nav-label">1. 학교코드</span>
              <input className="form-control" value={schoolCode} onChange={(event) => setSchoolCode(event.target.value)} placeholder="학교코드" />
              <span className="nav-label">2. 교사 선택</span>
              <input className="form-control" value={teacherName} onChange={(event) => setTeacherName(event.target.value)} placeholder="교사명을 입력하세요" />
            </>
          )}

          <span className="nav-label">{role === 'STUDENT' ? '2. 학급 선택' : '학급 보기'}</span>
          <div className="class-picker">
            <div className="select-wrapper">
              <select className="form-control" value={grade} onChange={(event) => setGrade(Number(event.target.value))}>
                {Array.from({ length: maxGrade }, (_, index) => index + 1).map((value) => <option key={value} value={value}>{value}학년</option>)}
              </select>
            </div>
            <div className="select-wrapper">
              <select className="form-control" value={classNum} onChange={(event) => setClassNum(Number(event.target.value))}>
                {Array.from({ length: maxClass }, (_, index) => index + 1).map((value) => <option key={value} value={value}>{value}반</option>)}
              </select>
            </div>
          </div>

          {role === 'ADMIN' && (
            <button className="btn btn-sidebar" onClick={() => setIsSettingsOpen(true)}>
              전체 설정
            </button>
          )}
        </div>

        <div className="sidebar-footer">
          컴시간 알리미 흐름 기반 프로토타입
        </div>
      </aside>

      <main className="main-content">
        <header className="page-header">
          <div className="header-info">
            <span className="eyebrow">{role === 'STUDENT' ? '학생 시간표' : role === 'TEACHER' ? `교사용 · ${schoolCode || '학교코드 없음'}` : '관리자'}</span>
            <h1>{pageTitle}</h1>
            <p>{pageDescription}</p>
          </div>
          <div className="header-actions">
            {role === 'ADMIN' && (
              <>
                <label className="btn btn-white" style={{ cursor: 'pointer' }}>엑셀 가져오기<input type="file" hidden onChange={handleFileUpload} accept=".xlsx, .xls" /></label>
                <button className="btn btn-white" onClick={downloadExcel}>엑셀 내보내기</button>
                <button className={`btn ${swapMode ? 'btn-primary' : 'btn-white'}`} onClick={() => { setSwapMode(!swapMode); setSelectedForSwap(null); }}>수업 교체</button>
                <button className="btn btn-white" onClick={() => setShowHistory(true)}>변경 이력</button>
                <button className="btn btn-white" onClick={handleAdminLogout}>관리자 로그아웃</button>
              </>
            )}
            <button className="btn btn-primary" onClick={() => window.print()}>인쇄/PDF</button>
          </div>
        </header>

        <section className="view-toolbar" aria-label="시간표 보기 설정">
          <div className="view-summary">
            <strong>{role === 'TEACHER' ? '교사 시간표' : '학급 시간표'}</strong>
            <span>{role === 'TEACHER' ? `${schoolCode || '학교코드'} · ${teacherName || '교사 선택'}` : `${schoolName || '학교'} · ${grade}학년 ${classNum}반`}</span>
          </div>
          <div className="week-tabs" aria-label="주간 선택">
            {(['THIS_WEEK', 'NEXT_WEEK'] as WeekMode[]).map((mode) => (
              <button key={mode} className={`week-tab ${weekMode === mode ? 'active' : ''}`} onClick={() => setWeekMode(mode)}>
                {weekLabels[mode]}
              </button>
            ))}
          </div>
        </section>

        {recentHistory.length > 0 && (
          <section className="change-notices" aria-label="최근 변경 알림">
            <div>
              <span className="eyebrow">실시간 변경 알림</span>
              <h2>최근 반영된 시간표 변경</h2>
            </div>
            <div className="notice-list">
              {recentHistory.map((item) => (
                <article key={item.id} className="change-notice">
                  <strong>{item.changeType}</strong>
                  <span>{item.reason}</span>
                  <small>{new Date(item.createdAt).toLocaleString()}</small>
                </article>
              ))}
            </div>
          </section>
        )}

        {role === 'TEACHER' && !teacherName.trim() && (
          <section className="empty-guidance">교사용 화면은 학교코드 입력 후 교사명을 선택하면 개인 시간표와 담당 학급 정보가 표시됩니다.</section>
        )}

        <div className="grid-container">
          <div className="grid-label">교시</div>
          {DAYS.map((day) => <div key={day} className="grid-label">{day}</div>)}

          {[1, 2, 3, 4, 5, 6, 7].map((period) => (
            <React.Fragment key={period}>
              <div className="grid-label period-label">{period}</div>
              {[1, 2, 3, 4, 5].map((day) => {
                const slot = getSlot(day, period);
                const isSelected = selectedForSwap && selectedForSwap.dayOfWeek === day && selectedForSwap.period === period;
                const changed = isChangedSlot(slot, day, period);
                const current = isCurrentPeriod(day, period);
                return (
                  <div
                    key={`${day}-${period}`}
                    className={`slot-card ${!slot ? 'empty' : ''} ${changed ? 'slot-changed' : ''} ${current ? 'slot-now' : ''} ${isSelected ? 'slot-selected' : ''}`}
                    onClick={() => handleCellClick(day, period)}
                  >
                    {changed && <span className="slot-badge changed">변경</span>}
                    {current && <span className="slot-badge now">Now</span>}
                    {slot ? (
                      <>
                        <div className="slot-subject">
                          {role === 'TEACHER' ? `${slot.grade}-${slot.classNumber}` : slot.subjectName}
                        </div>
                        <div className="slot-teacher">
                          {role === 'TEACHER' ? `${slot.subjectName} · ${slot.teacherName}` : slot.teacherName}
                        </div>
                      </>
                    ) : (
                      <div style={{ color: '#cbd5e1', fontSize: '1.5rem' }}>+</div>
                    )}
                  </div>
                );
              })}
            </React.Fragment>
          ))}
        </div>
      </main>

      {isSettingsOpen && (
        <div className="modal-overlay"><div className="modal-window" style={{ width: '520px' }}>
          <div className="modal-header">
            <h2 style={{ margin: 0, fontWeight: 800 }}>전체 설정</h2>
            <p style={{ margin: '0.5rem 0 0', opacity: 0.8 }}>학교의 학년과 반 범위를 조정합니다.</p>
          </div>
          <div className="modal-body">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1.5rem' }}>
              <div className="form-group">
                <label className="form-label">전체 학년</label>
                <div className="select-wrapper">
                  <select className="form-control" value={maxGrade} onChange={(event) => setMaxGrade(Number(event.target.value))}>
                    {Array.from({ length: 12 }, (_, index) => index + 1).map((value) => <option key={value} value={value}>{value}학년</option>)}
                  </select>
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">학년별 반 수</label>
                <div className="select-wrapper">
                  <select className="form-control" value={maxClass} onChange={(event) => setMaxClass(Number(event.target.value))}>
                    {Array.from({ length: 20 }, (_, index) => index + 1).map((value) => <option key={value} value={value}>{value}반</option>)}
                  </select>
                </div>
              </div>
            </div>
            <div style={{ display: 'flex', gap: '1rem', marginTop: '2.5rem' }}>
              <button className="btn btn-white" style={{ flex: 1 }} onClick={() => setIsSettingsOpen(false)}>닫기</button>
              <button className="btn btn-primary" style={{ flex: 1 }} onClick={() => setIsSettingsOpen(false)}>적용</button>
            </div>
          </div></div></div>
      )}

      {role === 'ADMIN' && isEditing && (
        <div className="modal-overlay"><div className="modal-window" style={{ width: '460px' }}>
          <div className="modal-header">
            <h2 style={{ margin: 0, fontWeight: 800 }}>수업 편집</h2>
            <p style={{ margin: '0.5rem 0 0', opacity: 0.8 }}>과목과 담당 교사를 수정합니다.</p>
          </div>
          <div className="modal-body">
            <div className="form-group"><label className="form-label">과목명</label><input className="form-control" value={currentSlot.subjectName || ''} onChange={(event) => setCurrentSlot({ ...currentSlot, subjectName: event.target.value })} /></div>
            <div className="form-group"><label className="form-label">담당 교사</label><input className="form-control" value={currentSlot.teacherName || ''} onChange={(event) => setCurrentSlot({ ...currentSlot, teacherName: event.target.value })} /></div>
            <div style={{ display: 'flex', gap: '1rem', marginTop: '2.5rem' }}>
              <button className="btn btn-white" style={{ flex: 1 }} onClick={() => setIsEditing(false)}>취소</button>
              <button className="btn btn-primary" style={{ flex: 1 }} onClick={saveSlot}>저장</button>
            </div>
            <button className="btn" style={{ width: '100%', marginTop: '1.5rem', color: '#ef4444', fontWeight: 700, fontSize: '0.8125rem' }} onClick={deleteSlot}>수업 비우기</button>
          </div></div></div>
      )}

      {showHistory && (
        <div className="modal-overlay"><div className="modal-window" style={{ width: '640px' }}>
          <div className="modal-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <h2 style={{ margin: 0, fontWeight: 800 }}>변경 이력</h2>
              <p style={{ margin: '0.25rem 0 0', opacity: 0.8 }}>시간표 변경 내역을 확인합니다.</p>
            </div>
            <button className="btn btn-white" style={{ padding: '0.5rem 1rem', fontSize: '0.75rem' }} onClick={() => setShowHistory(false)}>닫기</button>
          </div>
          <div className="modal-body" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            {history.map((item) => (
              <div key={item.id} style={{ padding: '1.5rem', border: '1px solid var(--border)', borderRadius: '16px', background: '#f8fafc', marginBottom: '1rem' }}>
                <div style={{ fontWeight: 800, fontSize: '0.75rem', color: 'var(--primary)', textTransform: 'uppercase', letterSpacing: '0.1em' }}>{item.changeType}</div>
                <div style={{ fontSize: '1rem', fontWeight: 600, marginTop: '0.5rem', color: '#1e293b' }}>{item.reason}</div>
                <div style={{ fontSize: '0.75rem', color: 'var(--text-sub)', marginTop: '1rem' }}>{new Date(item.createdAt).toLocaleString()}</div>
              </div>
            ))}
          </div></div></div>
      )}
    </div>
  );
};

export default App;
