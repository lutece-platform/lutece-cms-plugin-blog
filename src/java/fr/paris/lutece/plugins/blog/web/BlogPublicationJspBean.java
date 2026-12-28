/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.web;

import java.sql.Date;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.blog.service.BlogParameterService;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortlet;
import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortletHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.plugins.blog.business.portlet.PortletFilter;
import fr.paris.lutece.plugins.blog.business.portlet.PortletOrder;
import fr.paris.lutece.plugins.blog.service.BlogService;
import fr.paris.lutece.plugins.blog.service.PublishingService;
import fr.paris.lutece.plugins.blog.service.docsearch.BlogSearchService;
import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.portlet.PortletService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.util.url.UrlItem;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;

/**
 * This class provides the user interface to manage HtmlDoc features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManagePublicationBlogs.jsp", controllerPath = "jsp/admin/plugins/blog/", right = "BLOG_MANAGEMENT", securityTokenEnabled = true )
public class BlogPublicationJspBean extends BlogJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String UNAUTHORIZED_PUBLICATION = "Unauthorized publication";

    private static final long serialVersionUID = -2768032240064881165L;
    private static final String TEMPLATE_PUBLICATION_HTMLDOC = "/admin/plugins/blog/publication_blog.html";
    private static final String TEMPLATE_PORTLET_PAGE_PATH = "/admin/plugins/blog/portlet_page_path.html";

    // Properties for page titles

    // Properties
    private static final String PROPERTY_PAGE_TITLE_PUBLICATION_HTMLDOC = "blog.publication_blog.pageTitle";

    // Markers
    public static final String MARK_PORTLET_LIST = "portlet_list";
    private static final String MARK_PORTLET_FILTER_ERROR = "portlet_filter_error";
    private static final String MARK_ORDER_PORTLET = "order_portlet";
    private static final String MARK_ORDER_PORTLET_ASC = "order_portlet_asc";
    private static final String MARK_PORTLET = "portlet";
    private static final String MARK_LIST_PAGE = "page_list";

    private static final String MARK_DOCUMENT_LIST_PORTLET_LIST = "document_list_portlet_list";
    private static final String MARK_PORTLET_FILTER = "portlet_filter";

    // Properties

    // Validations

    // Views
    private static final String VIEW_MANAGE_PUBLICATION = "manageBlogsPublication";

    // Actions
    private static final String ACTION_PUBLISHE_DOCUMENT = "publishDocument";
    private static final String ACTION_UNPUBLISHE_DOCUMENT = "unPublishDocument";

    // Infos

    // Filter Marks
    // Parma
    private static final String PARAMETER_PUBLISHED_DATE = "dateBeginPublishing";
    private static final String PARAMETER_UNPUBLISHED_DATE = "dateEndPublishing";
    private static final String PARAMETER_PORTLET_ID = "idPortlet";

    private static final String PARAMETER_ORDER_PORTLET = "order_portlet";
    private static final String PARAMETER_ORDER_PORTLET_ASC = "order_portlet_asc";
    private static final String PARAMETER_PORTLET_FILTER_TYPE = "portlet_filter_type";
    private static final String PARAMETER_PORTLET_FILTER_VALUE = "portlet_filter_value";
    private static final String PARAMETER_FILTER_DATE_BEGIN_PUBLISHING = "filter_date_begin_publishing";
    private static final String PARAMETER_FILTER_DATE_END_PUBLISHING = "filter_date_end_publishing";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    private static final String PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE = "blog.listItems.itemsPerPage";
    private static final String PARAMETER_PAGE_INDEX = "page_index";

    private static final String PARAMETER_IS_DISPLAY_LATEST_PORTLETS = "is_display_latest_portlets";

    // Message
    private static final String ERROR_MESSAGE_NOT_NUMERIC_FIELD = "blog.message.notNumericField";
    private static final String ERROR_MESSAGE_MESSAGE_MANDATORY_SEARCH_FIELD = "blog.message.mandatory.searchField";
    private static final String ERROR_MESSAGE_INVALID_DATE = "blog.publication_blog.message.errorInvalidDate";
    private static final String ERROR_MESSAGE_INVALID_PERIOD = "blog.publication_blog.message.errorInvalidPeriod";

    // Session variable to store working values
    protected BlogPublication _blogPublication;
    
    @Inject
    private PortletService _portletService;

    /**
     * Build the Manage View
     * 
     * @param request
     *            The HTTP request
     * @return The page
     */
    @View( value = VIEW_MANAGE_PUBLICATION, securityTokenAction = ACTION_PUBLISHE_DOCUMENT )
    public String getManageBlogPublication( HttpServletRequest request )
    {
        int nId = Integer.parseInt( request.getParameter( PARAMETER_ID_BLOG ) );
        String strErrorFilter = null;
        _blogPublication = ( _blogPublication != null ) ? _blogPublication : new BlogPublication( );

        if ( _blog == null || ( _blog.getId( ) != nId ) )
        {

            _blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( nId );

        }
        PortletOrder pOrder = new PortletOrder( );
        String strOrderPortlet = request.getParameter( PARAMETER_ORDER_PORTLET );
        boolean bIsDisplayPortlets = ( ( request.getParameter( PARAMETER_IS_DISPLAY_LATEST_PORTLETS ) == null )
                || Boolean.valueOf( request.getParameter( PARAMETER_IS_DISPLAY_LATEST_PORTLETS ) ) );

        String strOrderPortletAsc = request.getParameter( PARAMETER_ORDER_PORTLET_ASC );
        int nOrderPortlet = -1;
        int nOrderPortletAsc = -1;

        Map<String, Object> model = getModel( );
        PortletFilter portletFilter = null;
        if ( !bIsDisplayPortlets )
        {

            portletFilter = new PortletFilter( );
            portletFilter.setPortletFilterType( request.getParameter( PARAMETER_PORTLET_FILTER_TYPE ) );
            portletFilter.setDisplayLatestPortlets( bIsDisplayPortlets );
            portletFilter.setSearchValue( request.getParameter( PARAMETER_PORTLET_FILTER_VALUE ) );
            String strDateBegin = request.getParameter( PARAMETER_FILTER_DATE_BEGIN_PUBLISHING );
            String strDateEnd = request.getParameter( PARAMETER_FILTER_DATE_END_PUBLISHING );
            portletFilter.setDateBeginPublishing( parseIsoDate( strDateBegin ) );
            portletFilter.setDateEndPublishing( parseIsoDate( strDateEnd ) );
            strErrorFilter = getPublicationPeriodError( strDateBegin, strDateEnd, portletFilter );
            if ( strErrorFilter == null )
            {
                strErrorFilter = setFillFilter( portletFilter );
            }

            if ( strErrorFilter != null )
            {
                model.put( MARK_PORTLET_FILTER_ERROR, strErrorFilter );
            }

        }

        if ( StringUtils.isNotBlank( strOrderPortlet ) && StringUtils.isNumeric( strOrderPortlet ) && StringUtils.isNotBlank( strOrderPortletAsc )
                && StringUtils.isNumeric( strOrderPortletAsc ) )
        {
            nOrderPortlet = Integer.parseInt( strOrderPortlet );
            nOrderPortletAsc = Integer.parseInt( strOrderPortletAsc );
            pOrder.setTypeOrder( nOrderPortlet );
            pOrder.setSortAsc( nOrderPortletAsc == PortletOrder.SORT_ASC );
        }

        Collection<ReferenceItem> listDocumentListPortlets = getListAuthorizedDocumentListPortlets( _blog.getId( ), pOrder,
                ( strErrorFilter == null ) ? portletFilter : null );
        java.util.List<ReferenceItem> listDocumentPortletsRef = new ArrayList<>( listDocumentListPortlets );
        model = getPaginatedListModel( request, MARK_DOCUMENT_LIST_PORTLET_LIST, listDocumentPortletsRef,
                getPublicationListUrl( request, nId, bIsDisplayPortlets ), model );
        model.put( MARK_BLOG, _blog );
        model.put( MARK_PORTLET_LIST, PublishingService.getInstance( ).getBlogsPortletstoPublish( ) );
        model.put( MARK_ORDER_PORTLET, nOrderPortlet );
        model.put( MARK_ORDER_PORTLET_ASC, nOrderPortletAsc );
        model.put( MARK_PORTLET_FILTER, portletFilter );
        putLinkTokens( request, model, ACTION_PUBLISHE_DOCUMENT, ACTION_PUBLISHE_DOCUMENT );
        return getPage( PROPERTY_PAGE_TITLE_PUBLICATION_HTMLDOC, TEMPLATE_PUBLICATION_HTMLDOC, model );
    }

    /**
     * Publish a document in the portlet
     * 
     * @param request
     * @return View mange publication
     * @throws ParseException
     */
    @Action( ACTION_PUBLISHE_DOCUMENT )
    public String doPublishDocument( HttpServletRequest request ) throws ParseException, AccessDeniedException
    {
        _blogPublication = ( _blogPublication != null ) ? _blogPublication : new BlogPublication( );
        populateBlogPublication( _blogPublication, request );

        // the permission to publish the post, not archived, in a portlet the screen offers to the user
        Blog blogToPublish = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( _blogPublication.getIdBlog( ) );
        if ( blogToPublish == null || blogToPublish.isArchived( ) || !isPublishAllowed( blogToPublish.getId( ) )
                || getListAuthorizedDocumentListPortlets( blogToPublish.getId( ), new PortletOrder( ), null ).stream( )
                        .noneMatch( item -> String.valueOf( _blogPublication.getIdPortlet( ) ).equals( item.getCode( ) ) ) )
        {
            // The core writes the refusal with the user
            LOGGER.debug( "Blog publication refused: post {}, portlet {}", _blogPublication.getIdBlog( ), _blogPublication.getIdPortlet( ) );
            throw new AccessDeniedException( UNAUTHORIZED_PUBLICATION );
        }

        if ( _blogPublication.getDateBeginPublishing( ) == null )
        {

            _blogPublication.setDateBeginPublishing( new Date( System.currentTimeMillis( ) ) );
        }
        if ( _blogPublication.getDateEndPublishing( ) == null )
        {
            _blogPublication.setDateEndPublishing(BlogParameterService.getInstance().getDefaultDateEndPublishing());
        }
        if ( _blogPublication.getIdPortlet( ) != 0 )
        {

            BlogPublicationHome.create( _blogPublication );

            _blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( _blogPublication.getIdBlog( ) );
            // Reindex now so the published / not published filters of the blog list are up to date
            BlogSearchService.getInstance( ).updateDocument( _blog );
        }

        return getManageBlogPublication( request );

    }

    /**
     * Unpublish a document in the portlet
     * 
     * @param request
     *            The request
     * @return view manage blog publication
     */
    @Action( value = ACTION_UNPUBLISHE_DOCUMENT, securityTokenAction = ACTION_PUBLISHE_DOCUMENT )
    public String doUnPublishDocument( HttpServletRequest request ) throws AccessDeniedException
    {
        _blogPublication = new BlogPublication( );
        populate( _blogPublication, request );

        // the permission to publish the post, and to manage the portlet it is removed from
        Portlet portlet = PortletHome.findByPrimaryKey( _blogPublication.getIdPortlet( ) );
        if ( !isPublishAllowed( _blogPublication.getIdBlog( ) ) || ( portlet != null && ( !_portletService.isAuthorized( portlet, getUser( ) )
                || !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE,
                        (User) getUser( ) ) ) ) )
        {
            // The core writes the refusal with the user
            LOGGER.debug( "Blog unpublication refused: post {}, portlet {}", _blogPublication.getIdBlog( ), _blogPublication.getIdPortlet( ) );
            throw new AccessDeniedException( UNAUTHORIZED_PUBLICATION );
        }

        BlogPublicationHome.remove( _blogPublication.getIdBlog( ), _blogPublication.getIdPortlet( ) );
        _blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( _blogPublication.getIdBlog( ) );
        if ( _blog != null )
        {
            // Reindex now so the published / not published filters of the blog list are up to date
            BlogSearchService.getInstance( ).updateDocument( _blog );
        }

        return getManageBlogPublication( request );

    }

    /**
     * Tells whether the current user holds the permission to publish a post
     *
     * @param nIdBlog
     *            the post
     * @return true if the user may publish or unpublish the post
     */
    private boolean isPublishAllowed( int nIdBlog )
    {
        return nIdBlog > 0 && RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nIdBlog ), Blog.PERMISSION_PUBLISH, (User) getUser( ) );
    }

    /**
     * Populate BlogPublication object
     * 
     * @param blogPublication
     *            The BlogPublication
     * @param request
     *            The request
     * @throws ParseException
     */
    private void populateBlogPublication( BlogPublication htmldocPublication, HttpServletRequest request ) throws ParseException
    {

        int nIdDoc = Integer.parseInt( request.getParameter( PARAMETER_ID_BLOG ) );
        String strIdPortlet = request.getParameter( PARAMETER_PORTLET_ID );
        int nIdPortlet = Integer.parseInt( strIdPortlet != null ? strIdPortlet : "0" );

        String dateBeginPublishingStr = request.getParameter( PARAMETER_PUBLISHED_DATE );
        String dateEndPublishingStr = request.getParameter( PARAMETER_UNPUBLISHED_DATE );
        java.sql.Date dateBeginPublishing = null;
        java.sql.Date dateEndPublishing = null;

        SimpleDateFormat sdf = new SimpleDateFormat( "dd/MM/yyyy" );
        java.util.Date parsed;

        if ( dateBeginPublishingStr != null && !dateBeginPublishingStr.isEmpty( ) )
        {
            parsed = sdf.parse( dateBeginPublishingStr );
            dateBeginPublishing = new java.sql.Date( parsed.getTime( ) );
        }
        if ( dateEndPublishingStr != null && !dateEndPublishingStr.isEmpty( ) )
        {
            parsed = sdf.parse( dateEndPublishingStr );
            dateEndPublishing = new java.sql.Date( parsed.getTime( ) );
        }
        int nBlogOrder = BlogListPortletHome.getMinDocBlogOrder( );
        nBlogOrder = nBlogOrder - 1;

        htmldocPublication.setIdBlog( nIdDoc );
        htmldocPublication.setIdPortlet( nIdPortlet );
        htmldocPublication.setDateBeginPublishing( dateBeginPublishing );
        htmldocPublication.setDateEndPublishing( dateEndPublishing );
        htmldocPublication.setBlogOrder( nBlogOrder );

    }

    /**
     * Fill the searchFilter
     * 
     * @param portletFilter
     *            {@link PortletFilter}
     * @return return error message if an error appear
     */
    public String setFillFilter( PortletFilter portletFilter )
    {
        String strErrorMessage = null;
        String strValue;

        if ( ( portletFilter.getSearchValue( ) != null ) && !portletFilter.getSearchValue( ).trim( ).equals( "" )
                && ( portletFilter.getPortletFilterType( ) != null ) )
        {
            strValue = portletFilter.getSearchValue( ).trim( );

            if ( portletFilter.getPortletFilterType( ).equals( PortletFilter.PAGE_NAME ) )
            {
                portletFilter.setPageName( strValue.split( PortletFilter.CONSTANTE_SPACE_STRING ) );
            }
            else
                if ( portletFilter.getPortletFilterType( ).equals( PortletFilter.PORTLET_NAME ) )
                {
                    portletFilter.setPortletName( strValue.split( PortletFilter.CONSTANTE_SPACE_STRING ) );
                }
                else
                    if ( portletFilter.getPortletFilterType( ).equals( PortletFilter.PAGE_ID ) )
                    {
                        if ( StringUtils.isNumeric( strValue ) )
                        {
                            portletFilter.setIdPage( Integer.parseInt( strValue ) );
                        }
                        else
                        {
                            strErrorMessage = I18nService.getLocalizedString( ERROR_MESSAGE_NOT_NUMERIC_FIELD, getLocale( ) );
                        }
                    }
        }

        else
            if ( !portletFilter.hasPublicationPeriod( ) )
            {
                strErrorMessage = I18nService.getLocalizedString( ERROR_MESSAGE_MESSAGE_MANDATORY_SEARCH_FIELD, getLocale( ) );
            }

        return strErrorMessage;
    }

    /**
     * Check the publication period of the portlet filter
     *
     * @param strDateBegin
     *            the start of the period as sent by the browser
     * @param strDateEnd
     *            the end of the period as sent by the browser
     * @param portletFilter
     *            the filter holding the parsed dates
     * @return the localized error message, or null if the period is valid
     */
    private String getPublicationPeriodError( String strDateBegin, String strDateEnd, PortletFilter portletFilter )
    {
        boolean bInvalidBegin = StringUtils.isNotBlank( strDateBegin ) && ( portletFilter.getDateBeginPublishing( ) == null );
        boolean bInvalidEnd = StringUtils.isNotBlank( strDateEnd ) && ( portletFilter.getDateEndPublishing( ) == null );

        if ( bInvalidBegin || bInvalidEnd )
        {
            return I18nService.getLocalizedString( ERROR_MESSAGE_INVALID_DATE, getLocale( ) );
        }
        if ( ( portletFilter.getDateBeginPublishing( ) != null ) && ( portletFilter.getDateEndPublishing( ) != null )
                && portletFilter.getDateBeginPublishing( ).after( portletFilter.getDateEndPublishing( ) ) )
        {
            return I18nService.getLocalizedString( ERROR_MESSAGE_INVALID_PERIOD, getLocale( ) );
        }

        return null;
    }

    /**
     * Build the URL of the portlet list, keeping the blog, the filter and the sort, so that the paginator links stay on the same list
     *
     * @param request
     *            the HTTP request
     * @param nIdBlog
     *            the blog identifier
     * @param bIsDisplayPortlets
     *            true if no filter is applied
     * @return the URL of the portlet list
     */
    private String getPublicationListUrl( HttpServletRequest request, int nIdBlog, boolean bIsDisplayPortlets )
    {
        UrlItem url = new UrlItem( getHomeUrl( request ) );
        url.addParameter( MVCUtils.PARAMETER_VIEW, VIEW_MANAGE_PUBLICATION );
        url.addParameter( PARAMETER_ID_BLOG, nIdBlog );
        url.addParameter( PARAMETER_IS_DISPLAY_LATEST_PORTLETS, String.valueOf( bIsDisplayPortlets ) );

        java.util.List<String> listKeptParameters = new ArrayList<>( java.util.Arrays.asList( PARAMETER_ORDER_PORTLET, PARAMETER_ORDER_PORTLET_ASC ) );
        if ( !bIsDisplayPortlets )
        {
            listKeptParameters.addAll( java.util.Arrays.asList( PARAMETER_PORTLET_FILTER_TYPE, PARAMETER_PORTLET_FILTER_VALUE,
                    PARAMETER_FILTER_DATE_BEGIN_PUBLISHING, PARAMETER_FILTER_DATE_END_PUBLISHING ) );
        }
        for ( String strParameter : listKeptParameters )
        {
            String strValue = request.getParameter( strParameter );
            if ( StringUtils.isNotBlank( strValue ) )
            {
                url.addParameter( strParameter, java.net.URLEncoder.encode( strValue, java.nio.charset.StandardCharsets.UTF_8 ) );
            }
        }

        return url.getUrl( );
    }

    /**
     * Parse a date sent by an HTML date input (yyyy-MM-dd)
     *
     * @param strDate
     *            the date sent by the browser
     * @return the date, or null if the value is blank or not a valid date
     */
    private static java.sql.Date parseIsoDate( String strDate )
    {
        if ( StringUtils.isBlank( strDate ) )
        {
            return null;
        }
        try
        {
            return java.sql.Date.valueOf( java.time.LocalDate.parse( strDate.trim( ) ) );
        }
        catch( java.time.format.DateTimeParseException e )
        {
            return null;
        }
    }

    /**
     * Get the list of authorized portlets.
     *
     * Check :
     * <ul>
     * <li>if user is authorized to manage DocumentListPortlet</li>
     * <li>if user is authorized to manage DocumentPortlet</li>
     * <li>For each portlet :
     * <ul>
     * <li>if user is authorized to manage the linked page</li>
     * <li>if portlet isn't in autopublication mode</li>
     * </ul>
     * </li>
     * </ul>
     *
     * @param nDocumentId
     *            The document id
     * @param pOrder
     *            The portlet order
     * @param pFilter
     *            The portlet filter
     * @return A collection of {@link ReferenceItem}
     */
    private Collection<ReferenceItem> getListAuthorizedDocumentListPortlets( int nDocumentId, PortletOrder pOrder, PortletFilter pFilter )
    {
        Collection<ReferenceItem> listPortlets = new ArrayList<>( );

        // Check role PERMISSION_MANAGE for DocumentListPortlet
        if ( RBACService.isAuthorized( PortletType.RESOURCE_TYPE, BlogListPortlet.RESOURCE_ID, PortletResourceIdService.PERMISSION_MANAGE, (User) getUser( ) ) )
        {
            listPortlets.addAll( BlogListPortletHome.findByFilter( nDocumentId, pOrder, pFilter ) );
        }

        // check ROLE PERMISSION_MANAGE for PAGE and WORKGROUP
        return filterByWorkgroup( listPortlets, pFilter );
    }

    /**
     * Filter the given portlets list by its workgroup
     *
     * @param listPortlets
     *            a collection of {@link ReferenceItem}
     * @param pFilter
     *            The portlet filter
     * @return a collection of {@link ReferenceItem}
     */
    private Collection<ReferenceItem> filterByWorkgroup( Collection<ReferenceItem> listPortlets, PortletFilter pFilter )
    {
        // check ROLE PERMISSION_MANAGE for PAGE and WORKGROUP
        Collection<ReferenceItem> listFilteredPortlets = new ArrayList<>( );

        // Check role PERMISSION_MANAGE for workgroup and page and check if
        // portlet isn't autopublished
        for ( ReferenceItem item : listPortlets )
        {
            Portlet portlet = PortletHome.findByPrimaryKey( Integer.parseInt( item.getCode( ) ) );

            if ( ( portlet != null ) && _portletService.isAuthorized( portlet, getUser( ) ) )
            {
                Map<String, Object> subModel = new HashMap<>( );
                subModel.put( MARK_LIST_PAGE, PortalService.getPagePath( PortletHome.findByPrimaryKey( Integer.parseInt( item.getCode( ) ) ).getPageId( ) ) );
                subModel.put( MARK_PORTLET, item );

                HtmlTemplate subTemplate = AppTemplateService.getTemplate( TEMPLATE_PORTLET_PAGE_PATH, getLocale( ), subModel );
                // The path is a label, written escaped by the page: the HTML the template escaped is decoded once
                item.setName( StringEscapeUtils.unescapeHtml4( subTemplate.getHtml( ) ) );

                listFilteredPortlets.add( item );

            }
        }

        return listFilteredPortlets;
    }

    /**
     * Return a model that contains the list and paginator infos
     *
     * @param request
     *            The HTTP request
     * @param strBookmark
     *            The bookmark
     * @param list
     *            The list of item
     * @param strManageJsp
     *            The JSP
     * @return The model
     */
    protected Map<String, Object> getPaginatedListModel( HttpServletRequest request, String strBookmark, java.util.List list, String strManageJsp, Map<String, Object> model)
    {
        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        int defaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE, 50 );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, defaultItemsPerPage );

        fr.paris.lutece.util.url.UrlItem url = new fr.paris.lutece.util.url.UrlItem( strManageJsp );
        String strUrl = url.getUrl( );

        // SORT
        String strSortedAttributeName = request.getParameter( MARK_SORTED_ATTRIBUTE );

        if ( strSortedAttributeName != null || _bIsSorted )
        {
            if ( strSortedAttributeName == null )
            {
                strSortedAttributeName = _strSortedAttributeName;
            }
            String strAscSort = request.getParameter( MARK_ASC_SORT );

            boolean bIsAscSort = Boolean.parseBoolean( strAscSort );
            if ( strAscSort == null )
            {
                bIsAscSort = _bIsAscSort;
            }

            java.util.Collections.sort( list, new fr.paris.lutece.util.sort.AttributeComparator( strSortedAttributeName, bIsAscSort ) );

            _bIsSorted = true;

            _strSortedAttributeName = strSortedAttributeName;
            _bIsAscSort = bIsAscSort;
        }

        // PAGINATOR
        LocalizedPaginator paginator = new LocalizedPaginator( list, _nItemsPerPage, strUrl, PARAMETER_PAGE_INDEX, _strCurrentPageIndex, getLocale( ) );


        model.put( MARK_NB_ITEMS_PER_PAGE, _nItemsPerPage );
        model.put( MARK_PAGINATOR, paginator );
        model.put( strBookmark, paginator.getPageItems( ) );

        return model;
    }

}
