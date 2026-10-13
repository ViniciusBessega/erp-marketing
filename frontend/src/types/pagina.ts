// Formato das listagens paginadas do Spring Data (modo VIA_DTO)
export interface Pagina<T> {
  content: T[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}
