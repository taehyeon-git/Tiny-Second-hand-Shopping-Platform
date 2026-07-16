import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, Camera, CheckCircle2, ImagePlus, Info, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'
import { Loading } from '../components/Loading'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import type { Category, ProductDetail } from '../types'

const schema = z.object({
  categoryId: z.coerce.number().positive('카테고리를 선택해 주세요.'),
  title: z.string().min(2, '상품명은 2자 이상 입력해 주세요.').max(120),
  description: z.string().min(10, '상품 설명은 10자 이상 입력해 주세요.').max(10000),
  price: z.coerce.number().min(1, '가격은 1원 이상이어야 합니다.').max(1_000_000_000),
  condition: z.enum(['NEW', 'LIKE_NEW', 'GOOD', 'FAIR', 'POOR']),
  region: z.string().min(1, '거래 지역을 입력해 주세요.').max(100),
  tradeMethod: z.enum(['DIRECT', 'SHIPPING', 'BOTH']),
  shippingFeeIncluded: z.boolean(),
})

type FormInput = z.input<typeof schema>
type FormValues = z.output<typeof schema>

export function ProductFormPage() {
  const { productId } = useParams()
  const editing = Boolean(productId)
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [files, setFiles] = useState<File[]>([])
  const [previewUrls, setPreviewUrls] = useState<string[]>([])
  const [serverError, setServerError] = useState('')
  const [saving, setSaving] = useState(false)
  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: () => api.get<Category[]>('/categories').then((r) => r.data),
  })
  const existing = useQuery({
    queryKey: ['product', productId],
    queryFn: () => api.get<ProductDetail>(`/products/${productId}`).then((r) => r.data),
    enabled: editing,
  })
  const imageOrder = useMutation({
    mutationFn: async ({ imageIds, primaryImageId }: { imageIds: number[]; primaryImageId: number }) => {
      await ensureCsrf()
      return api.put(`/products/${productId}/images/order`, { imageIds, primaryImageId })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['product', productId] }),
    onError: (error) => setServerError(errorMessage(error)),
  })
  const deleteExisting = useMutation({
    mutationFn: async (imageId: number) => {
      await ensureCsrf()
      return api.delete(`/products/${productId}/images/${imageId}`)
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['product', productId] }),
    onError: (error) => setServerError(errorMessage(error)),
  })
  const { control, register, handleSubmit, reset, formState: { errors } } = useForm<FormInput, unknown, FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      condition: 'GOOD',
      tradeMethod: 'BOTH',
      shippingFeeIncluded: false,
    },
  })
  const description = useWatch({ control, name: 'description' })

  useEffect(() => {
    if (!existing.data) return
    reset({
      categoryId: existing.data.categoryId,
      title: existing.data.title,
      description: existing.data.description,
      price: existing.data.price,
      condition: existing.data.condition,
      region: existing.data.region,
      tradeMethod: existing.data.tradeMethod,
      shippingFeeIncluded: existing.data.shippingFeeIncluded,
    })
  }, [existing.data, reset])

  useEffect(() => () => previewUrls.forEach((url) => URL.revokeObjectURL(url)), [previewUrls])

  function chooseImages(selected: FileList | null) {
    if (!selected) return
    previewUrls.forEach((url) => URL.revokeObjectURL(url))
    const next = Array.from(selected).slice(0, 8)
    setFiles(next)
    setPreviewUrls(next.map((file) => URL.createObjectURL(file)))
  }

  function removeImage(index: number) {
    URL.revokeObjectURL(previewUrls[index])
    setFiles((values) => values.filter((_, current) => current !== index))
    setPreviewUrls((values) => values.filter((_, current) => current !== index))
  }

  function arrangeExisting(imageId: number, direction: -1 | 0 | 1) {
    const current = [...(existing.data?.images ?? [])]
    const index = current.findIndex((image) => image.id === imageId)
    if (direction !== 0) {
      const target = index + direction
      if (index < 0 || target < 0 || target >= current.length) return
      ;[current[index], current[target]] = [current[target], current[index]]
    }
    const primary = direction === 0 ? imageId : current.find((image) => image.primary)?.id ?? imageId
    imageOrder.mutate({ imageIds: current.map((image) => image.id), primaryImageId: primary })
  }

  async function submit(values: FormValues) {
    setSaving(true)
    setServerError('')
    try {
      await ensureCsrf()
      const response = editing
        ? await api.put<ProductDetail>(`/products/${productId}`, values)
        : await api.post<ProductDetail>('/products', values)
      const id = response.data.id
      for (const [index, file] of files.entries()) {
        const body = new FormData()
        body.append('file', file)
        body.append('primary', String(index === 0 && !editing))
        await api.post(`/products/${id}/images`, body)
      }
      await queryClient.invalidateQueries({ queryKey: ['products'] })
      navigate(`/products/${id}`)
    } catch (error) {
      setServerError(errorMessage(error, '상품을 저장하지 못했습니다. 입력 내용을 확인해 주세요.'))
    } finally {
      setSaving(false)
    }
  }

  if (editing && existing.isLoading) return <Loading label="상품 정보를 불러오는 중" />

  return (
    <div className="page-container form-page">
      <Link className="back-link dark" to={editing ? `/products/${productId}` : '/products'}>
        <ArrowLeft size={17} /> 돌아가기
      </Link>
      <header className="page-heading">
        <p className="eyebrow">{editing ? 'EDIT ITEM' : 'SELL ITEM'}</p>
        <div>
          <h1>{editing ? '상품 정보 수정' : '내 물건 판매하기'}</h1>
          <p>상태와 거래 방법을 자세히 알려주면 더 좋은 이웃을 만날 수 있어요.</p>
        </div>
      </header>

      {serverError && <div className="form-alert">{serverError}</div>}
      <form className="product-form" onSubmit={handleSubmit(submit)}>
        <section className="form-card">
          <div className="form-card-heading"><span>1</span><div><h2>상품 사진</h2><p>첫 번째 사진이 대표 이미지로 보여요.</p></div></div>
          <div className="image-uploader">
            <label className="upload-tile">
              <input
                type="file"
                accept="image/jpeg,image/png"
                multiple
                onChange={(event) => chooseImages(event.target.files)}
              />
              <ImagePlus />
              <strong>사진 추가</strong>
              <small>{files.length}/8</small>
            </label>
            {editing && existing.data?.images.map((image) => (
              <div className="preview-tile existing" key={image.id}>
                <img src={image.thumbnailUrl || image.imageUrl} alt="등록된 상품 이미지" />
                {image.primary && <span>대표</span>}
                <div className="image-controls">
                  <button type="button" aria-label="이미지 앞으로" onClick={() => arrangeExisting(image.id, -1)}>←</button>
                  <button type="button" aria-label="대표 이미지 설정" onClick={() => arrangeExisting(image.id, 0)}>대표</button>
                  <button type="button" aria-label="이미지 뒤로" onClick={() => arrangeExisting(image.id, 1)}>→</button>
                  <button type="button" aria-label="등록 이미지 삭제" onClick={() => deleteExisting.mutate(image.id)}><Trash2 /></button>
                </div>
              </div>
            ))}
            {previewUrls.map((url, index) => (
              <div className="preview-tile" key={url}>
                <img src={url} alt={`업로드 예정 이미지 ${index + 1}`} />
                {index === 0 && !editing && <span>대표</span>}
                <button type="button" aria-label="이미지 제거" onClick={() => removeImage(index)}><Trash2 /></button>
              </div>
            ))}
          </div>
          <p className="form-hint"><Info size={15} /> JPEG·PNG만 가능하며, 파일당 5MB·상품당 최대 8장입니다.</p>
        </section>

        <section className="form-card">
          <div className="form-card-heading"><span>2</span><div><h2>기본 정보</h2><p>구매자가 이해하기 쉽게 적어 주세요.</p></div></div>
          <div className="form-grid">
            <label className="full">상품명
              <input {...register('title')} placeholder="예: 후지필름 미러리스 카메라 풀세트" />
              {errors.title && <small className="field-error">{errors.title.message}</small>}
            </label>
            <label>카테고리
              <select {...register('categoryId')}>
                <option value="">선택해 주세요</option>
                {(categories.data ?? []).map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
              </select>
              {errors.categoryId && <small className="field-error">{errors.categoryId.message}</small>}
            </label>
            <label>가격
              <div className="price-field"><input type="number" {...register('price')} placeholder="0" /><span>원</span></div>
              {errors.price && <small className="field-error">{errors.price.message}</small>}
            </label>
            <label className="full">상품 설명
              <textarea {...register('description')} rows={8} placeholder={'구매 시기, 사용감, 구성품, 하자 여부를 솔직하게 적어 주세요.\n개인 연락처나 외부 메신저 아이디는 입력할 수 없습니다.'} />
              <small className="counter">{description?.length ?? 0}/10,000</small>
              {errors.description && <small className="field-error">{errors.description.message}</small>}
            </label>
          </div>
        </section>

        <section className="form-card">
          <div className="form-card-heading"><span>3</span><div><h2>상태와 거래 방법</h2><p>실제 상품과 맞는 정보를 선택해 주세요.</p></div></div>
          <fieldset className="radio-cards">
            <legend>상품 상태</legend>
            {[
              ['NEW', '새 상품', '미개봉 또는 사용하지 않음'],
              ['LIKE_NEW', '사용감 거의 없음', '짧게 사용해 매우 깨끗함'],
              ['GOOD', '상태 좋음', '일상적인 사용감만 있음'],
              ['FAIR', '사용감 있음', '눈에 띄는 사용 흔적이 있음'],
              ['POOR', '수리·손질 필요', '하자나 수리가 필요함'],
            ].map(([value, title, description]) => (
              <label key={value}>
                <input type="radio" value={value} {...register('condition')} />
                <span><CheckCircle2 /><strong>{title}</strong><small>{description}</small></span>
              </label>
            ))}
          </fieldset>
          <fieldset className="radio-cards trade-cards">
            <legend>거래 방법</legend>
            {[
              ['DIRECT', '직거래', '약속 장소와 시간을 정해 만나요.'],
              ['SHIPPING', '택배 거래', '배송지와 송장을 안전하게 공유해요.'],
              ['BOTH', '둘 다 가능', '구매자와 방법을 선택할 수 있어요.'],
            ].map(([value, title, description]) => (
              <label key={value}>
                <input type="radio" value={value} {...register('tradeMethod')} />
                <span><Camera /><strong>{title}</strong><small>{description}</small></span>
              </label>
            ))}
          </fieldset>
          <div className="form-grid">
            <label>거래 지역<input {...register('region')} placeholder="예: 서울 마포구" />{errors.region && <small className="field-error">{errors.region.message}</small>}</label>
            <label className="check-label form-check"><input type="checkbox" {...register('shippingFeeIncluded')} /> 택배비가 가격에 포함되어 있어요</label>
          </div>
        </section>

        <div className="sticky-submit">
          <p><ShieldCheckIcon /> 금지 물품과 위험 문구는 등록 전에 자동 확인됩니다.</p>
          <button className="button primary large" disabled={saving}>{saving ? '안전하게 저장 중…' : editing ? '수정 완료' : '상품 등록'}</button>
        </div>
      </form>
    </div>
  )
}

function ShieldCheckIcon() {
  return <span aria-hidden="true">✓</span>
}
