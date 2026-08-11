import React, { useState } from 'react'

export default function App() {
  const [file, setFile] = useState(null)
  const [jd, setJd] = useState('')
  const [preview, setPreview] = useState('')
  const [downloadPath, setDownloadPath] = useState('')
  const [loading, setLoading] = useState(false)

  async function handleSubmit(e) {
    e.preventDefault()
    if (!file) return alert('Please upload a DOCX file')
    setLoading(true)
    const fd = new FormData()
    fd.append('cv', file)
    fd.append('jdText', jd)

    const resp = await fetch('http://localhost:8080/api/tailor', { method:'POST', body: fd })
    if (!resp.ok) {
      setLoading(false)
      return alert('Server error')
    }
    const data = await resp.json()
    setPreview(data.previewHtml)
    setDownloadPath(data.downloadPath)
    setLoading(false)
  }

  return (
    <div style={{padding:20, maxWidth:900, margin:'0 auto', fontFamily:'Arial'}}>
      <h1>CV Tailor — phi2 (Ollama) prototype</h1>
      <form onSubmit={handleSubmit}>
        <div>
          <label>Upload CV (.docx):</label><br/>
          <input type="file" accept=".docx" onChange={(e)=>setFile(e.target.files[0])} />
        </div>
        <div style={{marginTop:12}}>
          <label>Paste Job Description:</label><br/>
          <textarea rows={8} style={{width:'100%'}} value={jd} onChange={(e)=>setJd(e.target.value)} />
        </div>
        <div style={{marginTop:12}}>
          <button type="submit" disabled={loading}>{loading? 'Tailoring...':'Tailor CV'}</button>
        </div>
      </form>

      <h3>Preview</h3>
      <div style={{border:'1px solid #ddd', padding:12, minHeight:120}} dangerouslySetInnerHTML={{__html: preview}} />

      {downloadPath && (
        <div style={{marginTop:12}}>
          <a href={`/api/download?path=${encodeURIComponent(downloadPath)}`}>Download tailored DOCX</a>
        </div>
      )}
    </div>
  )
}
