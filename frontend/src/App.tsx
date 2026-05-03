import React, { useState, useEffect } from 'react';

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
}

const App: React.FC = () => {
  const [role, setRole] = useState<'ADMIN' | 'TEACHER' | 'STUDENT'>('STUDENT');
  const [teacherName, setTeacherName] = useState('');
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

  const fetchTimetable = async () => {
    try {
      const url = role === 'TEACHER' 
        ? `/api/v1/timetables/1/all` 
        : `/api/v1/timetables/1/view?grade=${grade}&classNumber=${classNum}`;
      
      const response = await fetch(url);
      if (response.ok) {
        let data: Slot[] = await response.json();
        if (role === 'TEACHER') {
          const searchName = teacherName.trim();
          if (searchName) data = data.filter(s => s.teacherName.trim() === searchName);
          else data = [];
        }
        setSlots(data);
      }
    } catch (error) { console.error(error); }
  };

  const fetchHistory = async () => {
    try {
      const response = await fetch(`/api/v1/timetables/1/history`);
      if (response.ok) setHistory(await response.json());
    } catch (error) { console.error(error); }
  };

  useEffect(() => { fetchTimetable(); }, [grade, classNum, role, teacherName]);
  useEffect(() => { if (showHistory) fetchHistory(); }, [showHistory]);

  const handleRoleChange = (newRole: string) => {
    if (newRole === 'ADMIN') {
      const password = window.prompt('ADMIN PASSWORD:');
      if (password === 'admin1234') setRole('ADMIN');
      else alert('INVALID PASSWORD');
    } else setRole(newRole as any);
  };

  const getSlot = (day: number, period: number) => slots.find(s => s.dayOfWeek === day && s.period === period);

  const saveSlot = async () => {
    await fetch('/api/v1/timetables/1/slots', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...currentSlot, grade, classNumber: classNum }),
    });
    setIsEditing(false); fetchTimetable();
  };

  const deleteSlot = async () => {
    await fetch('/api/v1/timetables/1/slots', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ dayOfWeek: currentSlot.dayOfWeek, period: currentSlot.period, subjectName: '', teacherName: '', grade, classNumber: classNum }),
    });
    setIsEditing(false); fetchTimetable();
  };

  const handleFileUpload = (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (file) {
      const formData = new FormData();
      formData.append('file', file);
      fetch('/api/v1/timetables/1/excel/upload', { method: 'POST', body: formData })
        .then(res => { if (res.ok) fetchTimetable(); });
    }
  };

  const handleCellClick = (day: number, period: number) => {
    if (role !== 'ADMIN') return;
    const slot = getSlot(day, period);
    if (swapMode) {
      if (!selectedForSwap) { if (slot) setSelectedForSwap(slot); }
      else {
        if (slot && selectedForSwap.id !== slot.id) {
          fetch(`/api/v1/timetables/1/swap?slotAId=${selectedForSwap.id}&slotBId=${slot.id}`, { method: 'POST' })
            .then(() => { fetchTimetable(); setSwapMode(false); setSelectedForSwap(null); });
        } else { setSwapMode(false); setSelectedForSwap(null); }
      }
    } else {
      setCurrentSlot(slot || { dayOfWeek: day, period: period, subjectName: '', teacherName: '' });
      setIsEditing(true);
    }
  };

  return (
    <div className="app-container">
      <aside className="sidebar">
        <div className="logo">
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"></path><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"></path></svg>
          ACADEMIA PRO
        </div>

        <div className="sidebar-nav">
          <span className="nav-label">Access Control</span>
          <div className="select-wrapper">
            <select className="form-control" value={role} onChange={(e) => handleRoleChange(e.target.value)}>
              <option value="STUDENT">Student View</option>
              <option value="TEACHER">Teacher Portal</option>
              <option value="ADMIN">Administrator</option>
            </select>
          </div>

          {role === 'TEACHER' && (
            <>
              <span className="nav-label">Identity</span>
              <input className="form-control" value={teacherName} onChange={e => setTeacherName(e.target.value)} placeholder="Full Name" />
            </>
          )}

          <span className="nav-label">Campus Selection</span>
          <div style={{ display: 'flex', gap: '0.75rem' }}>
            <div className="select-wrapper">
              <select className="form-control" value={grade} onChange={(e) => setGrade(Number(e.target.value))}>
                {Array.from({length: maxGrade}, (_, i) => i + 1).map(n => <option key={n} value={n}>G{n}</option>)}
              </select>
            </div>
            <div className="select-wrapper">
              <select className="form-control" value={classNum} onChange={(e) => setClassNum(Number(e.target.value))}>
                {Array.from({length: maxClass}, (_, i) => i + 1).map(n => <option key={n} value={n}>C{n}</option>)}
              </select>
            </div>
          </div>

          {role === 'ADMIN' && (
            <button className="btn btn-white" style={{ width: '100%', marginTop: '1.5rem', background: 'rgba(255,255,255,0.05)', color: '#fff', border: '1px solid #334155' }} onClick={() => setIsSettingsOpen(true)}>
              Master Config
            </button>
          )}
        </div>
        
        <div className="sidebar-footer" style={{ marginTop: 'auto', fontSize: '0.75rem', color: '#475569' }}>
          &copy; 2026 ACADEMIA PRO
        </div>
      </aside>

      <main className="main-content">
        <header className="page-header">
          <div className="header-info">
            <h1>{role === 'TEACHER' ? (teacherName ? `${teacherName}'s Schedule` : 'Teacher Portal') : role === 'STUDENT' ? `Class ${grade}-${classNum}` : 'Master Dashboard'}</h1>
            <p>{swapMode ? (selectedForSwap ? 'Select target destination' : 'Select class to relocate') : 'Experience the next generation of academic planning.'}</p>
          </div>
          <div className="header-actions">
            {role === 'ADMIN' && (
              <>
                <label className="btn btn-white" style={{ cursor: 'pointer' }}>Import<input type="file" hidden onChange={handleFileUpload} accept=".xlsx, .xls" /></label>
                <button className="btn btn-white" onClick={() => window.open('/api/v1/timetables/1/excel/download')}>Export</button>
                <button className={`btn ${swapMode ? 'btn-primary' : 'btn-white'}`} onClick={() => {setSwapMode(!swapMode); setSelectedForSwap(null);}}>Swap</button>
                <button className="btn btn-white" onClick={() => setShowHistory(true)}>Logs</button>
              </>
            )}
            <button className="btn btn-primary" onClick={() => window.print()}>Generate PDF</button>
          </div>
        </header>

        <div className="grid-container">
          <div className="grid-label">Period</div>
          {['MON', 'TUE', 'WED', 'THU', 'FRI'].map(day => <div key={day} className="grid-label">{day}</div>)}
          
          {[1, 2, 3, 4, 5, 6, 7].map(period => (
            <React.Fragment key={period}>
              <div className="grid-label period-label">{period}</div>
              {[1, 2, 3, 4, 5].map(day => {
                const slot = getSlot(day, period);
                const isSelected = selectedForSwap && selectedForSwap.dayOfWeek === day && selectedForSwap.period === period;
                return (
                  <div key={`${day}-${period}`} 
                       className={`slot-card ${!slot ? 'empty' : ''}`} 
                       onClick={() => handleCellClick(day, period)}
                       style={{ 
                         borderColor: isSelected ? 'var(--primary)' : '',
                         background: isSelected ? '#fff' : '',
                         boxShadow: isSelected ? '0 0 0 4px var(--primary-light)' : ''
                       }}>
                    {slot ? (
                      <>
                        <div className="slot-subject">
                          {role === 'TEACHER' ? `${slot.grade}-${slot.classNumber}` : slot.subjectName}
                        </div>
                        <div className="slot-teacher">
                          {role === 'TEACHER' ? slot.subjectName : slot.teacherName}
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
            <h2 style={{ margin: 0, fontWeight: 800 }}>Master Configuration</h2>
            <p style={{ margin: '0.5rem 0 0', opacity: 0.8 }}>Scale your institution's limits.</p>
          </div>
          <div className="modal-body">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1.5rem' }}>
              <div className="form-group">
                <label className="form-label">Total Grades</label>
                <div className="select-wrapper">
                  <select className="form-control" value={maxGrade} onChange={e => setMaxGrade(Number(e.target.value))}>
                    {Array.from({length: 12}, (_, i) => i + 1).map(n => <option key={n} value={n}>{n} Grades</option>)}
                  </select>
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Classes Per Grade</label>
                <div className="select-wrapper">
                  <select className="form-control" value={maxClass} onChange={e => setMaxClass(Number(e.target.value))}>
                    {Array.from({length: 20}, (_, i) => i + 1).map(n => <option key={n} value={n}>{n} Classes</option>)}
                  </select>
                </div>
              </div>
            </div>
            <div style={{ display: 'flex', gap: '1rem', marginTop: '2.5rem' }}>
              <button className="btn btn-white" style={{ flex: 1 }} onClick={() => setIsSettingsOpen(false)}>Dismiss</button>
              <button className="btn btn-primary" style={{ flex: 1 }} onClick={() => setIsSettingsOpen(false)}>Apply Global</button>
            </div>
          </div></div></div>
      )}

      {role === 'ADMIN' && isEditing && (
        <div className="modal-overlay"><div className="modal-window" style={{ width: '460px' }}>
          <div className="modal-header">
            <h2 style={{ margin: 0, fontWeight: 800 }}>Edit Session</h2>
            <p style={{ margin: '0.5rem 0 0', opacity: 0.8 }}>Update subject and instructor.</p>
          </div>
          <div className="modal-body">
            <div className="form-group"><label className="form-label">Subject Title</label><input className="form-control" value={currentSlot.subjectName || ''} onChange={e => setCurrentSlot({...currentSlot, subjectName: e.target.value})} /></div>
            <div className="form-group"><label className="form-label">Lead Instructor</label><input className="form-control" value={currentSlot.teacherName || ''} onChange={e => setCurrentSlot({...currentSlot, teacherName: e.target.value})} /></div>
            <div style={{ display: 'flex', gap: '1rem', marginTop: '2.5rem' }}>
              <button className="btn btn-white" style={{ flex: 1 }} onClick={() => setIsEditing(false)}>Cancel</button>
              <button className="btn btn-primary" style={{ flex: 1 }} onClick={saveSlot}>Commit Update</button>
            </div>
            <button className="btn" style={{ width: '100%', marginTop: '1.5rem', color: '#ef4444', fontWeight: 700, fontSize: '0.8125rem' }} onClick={deleteSlot}>PURGE SESSION</button>
          </div></div></div>
      )}

      {showHistory && (
        <div className="modal-overlay"><div className="modal-window" style={{ width: '640px' }}>
          <div className="modal-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <h2 style={{ margin: 0, fontWeight: 800 }}>Audit Logs</h2>
              <p style={{ margin: '0.25rem 0 0', opacity: 0.8 }}>Traceable system modifications.</p>
            </div>
            <button className="btn btn-white" style={{ padding: '0.5rem 1rem', fontSize: '0.75rem' }} onClick={() => setShowHistory(false)}>Close</button>
          </div>
          <div className="modal-body" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            {history.map(h => (
              <div key={h.id} style={{ padding: '1.5rem', border: '1px solid var(--border)', borderRadius: '16px', background: '#f8fafc', marginBottom: '1rem' }}>
                <div style={{ fontWeight: 800, fontSize: '0.75rem', color: 'var(--primary)', textTransform: 'uppercase', letterSpacing: '0.1em' }}>{h.changeType}</div>
                <div style={{ fontSize: '1rem', fontWeight: 600, marginTop: '0.5rem', color: '#1e293b' }}>{h.reason}</div>
                <div style={{ fontSize: '0.75rem', color: 'var(--text-sub)', marginTop: '1rem' }}>{new Date(h.createdAt).toLocaleString()}</div>
              </div>
            ))}
          </div></div></div>
      )}
    </div>
  );
};

export default App;
