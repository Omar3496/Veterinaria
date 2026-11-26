import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { User, CreditCard, Phone, LogOut, CheckCircle2 } from 'lucide-react'
import api from '../api/axiosConfig'
import { useAuthStore } from '../store/authStore'
import Input from '../components/ui/Input'

export default function CompletarPerfil() {
  const navigate = useNavigate()
  const role = useAuthStore((state) => state.role)
  const logout = useAuthStore((state) => state.logout)

  const [checking, setChecking] = useState(true)
  const [nombre, setNombre] = useState('')
  const [dni, setDni] = useState('')
  const [telefono, setTelefono] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (role !== 'Cliente') {
      navigate('/dashboard', { replace: true })
      return
    }

    let cancelled = false
    api.get('/api/clientes/me')
      .then(() => {
        if (!cancelled) {
          navigate('/portal', { replace: true })
        }
      })
      .catch((err) => {
        if (cancelled) return
        if (err.response?.status === 404) {
          setChecking(false)
        } else if (err.response?.status === 401) {
          logout()
          navigate('/login', { replace: true })
        } else {
          setChecking(false)
        }
      })

    return () => {
      cancelled = true
    }
  }, [role, navigate, logout])

  const handleSubmit = async (e) => {
    e.preventDefault()
    setLoading(true)
    setError('')
    try {
      await api.post('/api/clientes/me', { nombre, dni, telefono })
      navigate('/portal', { replace: true })
    } catch (err) {
      const detail = err.response?.data?.detail
      setError(detail || 'No se pudo guardar tu perfil. Verifica los datos e intenta nuevamente.')
    } finally {
      setLoading(false)
    }
  }

  if (checking) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50">
        <div className="text-center space-y-3">
          <div className="animate-spin rounded-full h-8 w-8 border-2 border-[#047857] border-b-transparent mx-auto"></div>
          <p className="text-sm font-medium text-slate-600">Verificando perfil...</p>
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col justify-center items-center px-4 py-10">
      <div className="w-full max-w-md bg-white rounded-2xl shadow-xl border border-slate-100 p-8">
        <div className="flex items-center justify-between mb-6">
          <img src="/logo-dark.png" alt="SIRBULL PET" className="h-12 w-auto object-contain" />
          <button
            type="button"
            onClick={() => {
              logout()
              navigate('/login', { replace: true })
            }}
            className="flex items-center gap-1.5 text-xs font-bold text-slate-400 hover:text-rose-600 transition-colors"
          >
            <LogOut className="w-4 h-4" /> Cerrar sesión
          </button>
        </div>

        <div className="mb-6">
          <h1 className="text-2xl font-extrabold text-slate-900 tracking-tight">Completa tu perfil</h1>
          <p className="text-sm text-slate-500 mt-1">
            Ingresa tus datos para habilitar tu Portal de Cliente y gestionar tus mascotas y citas.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <Input
            label="Nombre completo"
            type="text"
            value={nombre}
            onChange={(e) => setNombre(e.target.value)}
            required
            icon={User}
            labelClassName="text-sm font-medium text-slate-600 normal-case tracking-normal"
            placeholder="Ej. María García"
          />

          <Input
            label="DNI"
            type="text"
            value={dni}
            onChange={(e) => setDni(e.target.value)}
            required
            icon={CreditCard}
            labelClassName="text-sm font-medium text-slate-600 normal-case tracking-normal"
            placeholder="Ej. 71234567"
          />

          <Input
            label="Teléfono"
            type="tel"
            value={telefono}
            onChange={(e) => setTelefono(e.target.value)}
            required
            icon={Phone}
            labelClassName="text-sm font-medium text-slate-600 normal-case tracking-normal"
            placeholder="Ej. 987654321"
          />

          {error && (
            <div className="p-3 rounded-lg bg-red-50 text-red-600 text-sm font-medium border border-red-200 flex items-center">
              <div className="w-2 h-2 rounded-full bg-red-500 mr-3 shrink-0"></div>
              <span>{error}</span>
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3.5 rounded-xl bg-[#047857] text-white font-bold uppercase tracking-wide text-sm hover:bg-[#065F46] transition-colors flex items-center justify-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed mt-2"
          >
            {loading ? (
              <>
                <span className="animate-spin rounded-full h-5 w-5 border-2 border-white border-b-transparent"></span>
                Guardando...
              </>
            ) : (
              <>
                <CheckCircle2 className="w-5 h-5" /> Guardar y continuar
              </>
            )}
          </button>
        </form>
      </div>
    </div>
  )
}
